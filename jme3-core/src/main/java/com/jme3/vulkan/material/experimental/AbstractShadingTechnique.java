package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.bounding.BoundingBox;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.IdxBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.mesh.lod.LodContext;
import com.jme3.vulkan.mesh.lod.LodSelector;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.Pipeline;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.LodSelectorType;
import com.jme3.vulkan.shadergen.Shader;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Base of {@link ShadingTechnique techniques} that render the nodes carrying a tag with a single
 * generated {@link Shader}. It compiles the shader, creates its pipeline layout, and caches a
 * pipeline per {@link PipelineKey}. Meshes are drawn with a zero-filled null vertex buffer bound for
 * every vertex attribute they lack, so meshes with the same buffer layouts share a pipeline whatever
 * attributes they lack.
 * <p>
 * Rendering puts each node given in a {@link RenderBucket} by the {@link RenderKey}
 * {@link #createRenderKey created} for it, so nodes with equal keys share one, and hands the
 * buckets to {@link #renderBuckets}. Buckets are in the order of their first node, except that
 * buckets with equal pipelines are put next to each other; the nodes of a bucket keep the order
 * given. A {@link com.jme3.vulkan.render.Bucket} that needs its nodes drawn in a strict order hands
 * them over one at a time.
 *
 * @param <S> shader type
 * @param <K> render key type
 */
public abstract class AbstractShadingTechnique <S extends Shader, K extends RenderKey> implements ShadingTechnique {

    protected final Scene scene;
    protected final Engine engine;
    protected final S shader;
    protected final PipelineLayout layout;
    private final String tag;
    // read by every vertex attribute a mesh lacks; null attributes read 4 bytes at offset zero
    private final GpuBuffer nullVertexBuffer;
    private final Map<PipelineKey, Pipeline> pipelineCache = new HashMap<>();
    private final LodContext lodContext = new LodContext();
    private final BoundingBox tempBounds = new BoundingBox();

    // the buckets being rendered, and every bucket created, to reuse
    private final List<RenderBucket<K>> buckets = new ArrayList<>();
    private final List<RenderBucket<K>> bucketPool = new ArrayList<>();
    private final Map<K, RenderBucket<K>> bucketsByKey = new HashMap<>();
    // index of the first bucket with each pipeline, which orders the buckets with that pipeline
    private final Map<PipelineKey, Integer> pipelineOrder = new HashMap<>();
    private final Comparator<RenderBucket<K>> byPipeline =
            Comparator.comparingInt(b -> pipelineOrder.get(b.getKey().getPipeline()));

    /**
     * Compiles {@code shader} and listens for {@code tag} in {@code scene}.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param shader shader to render with, not yet compiled
     * @param tag tag of the nodes to render
     * @param descriptorKeyCount number of descriptor keys the shader allocates descriptor sets for
     */
    protected AbstractShadingTechnique(Scene scene, Engine engine, FrameCycle frames, S shader, String tag, int descriptorKeyCount) {
        this.scene = scene;
        this.engine = engine;
        this.shader = shader;
        this.tag = tag;
        shader.compile(engine, frames, descriptorKeyCount);
        layout = engine.createPipelineLayout(shader);
        // written once from the host, so it must be mappable
        nullVertexBuffer = engine.createBuffer(BufferType.Streaming, 16, GpuBuffer.Role.Vertex);
        MemoryUtil.memSet(nullVertexBuffer.cache().getAddress(), 0, nullVertexBuffer.capacity());
        nullVertexBuffer.flushCache();
        scene.addTagListener(tag, this);
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {
        if (nodes.isEmpty()) {
            return;
        }
        try {
            lodContext.setViewPort(vp);
            for (int i = 0, n = nodes.size(); i < n; i++) {
                int node = nodes.get(i);
                K key = createRenderKey(vp, node);
                configureKey(vp, node, key);
                key.seal();
                bucketOf(key).add(node);
            }
            // stable, so buckets with the same pipeline keep the order they were created in
            buckets.sort(byPipeline);
            renderBuckets(cmd, vp, buckets);
        } finally {
            // keys are not held past the frame, so neither are their meshes and textures
            for (RenderBucket<K> b : buckets) {
                b.reset(null);
            }
            buckets.clear();
            bucketsByKey.clear();
            pipelineOrder.clear();
        }
    }

    /**
     * Gets the bucket of the nodes with {@code key}, creating it if needed.
     */
    private RenderBucket<K> bucketOf(K key) {
        RenderBucket<K> bucket = bucketsByKey.get(key);
        if (bucket == null) {
            if (bucketPool.size() == buckets.size()) {
                bucketPool.add(new RenderBucket<>());
            }
            bucket = bucketPool.get(buckets.size());
            bucket.reset(key);
            pipelineOrder.putIfAbsent(key.getPipeline(), buckets.size());
            buckets.add(bucket);
            bucketsByKey.put(key, bucket);
        }
        return bucket;
    }

    /**
     * Creates the key {@code node} is drawn with, from its pipeline key, e.g.
     * {@link PipelineKey#create(com.jme3.vulkan.scene.Node, Shader, PipelineLayout,
     * com.jme3.vulkan.pipeline.framebuffer.FrameBuffer) created} for it, its mesh, the LOD
     * {@link #selectLod selected} for it and whatever else its draw depends on, such as textures.
     * The key is then {@link #configureKey configured} and sealed. Nodes with equal keys are drawn
     * together.
     *
     * @param vp viewport rendering the node
     * @param node node id, of a node {@link #select selected} by this technique
     * @return render key
     */
    protected abstract K createRenderKey(ViewPort vp, int node);

    /**
     * Configures {@code node}'s render key while it is open, before it is sealed and bucketed:
     * {@link RenderKey#specialize sets the specialization constants} the node's pipeline
     * needs, and changes the key's {@link RenderKey#getPipeline() pipeline key}, e.g. for a pass's
     * render state. Constants not set keep the default their shader declared. Overrides should
     * call this method of their superclass.
     *
     * @param vp viewport rendering the node
     * @param node node id, of a node {@link #select selected} by this technique
     * @param key open render key {@link #createRenderKey created} for the node
     */
    protected void configureKey(ViewPort vp, int node, K key) {}

    /**
     * Draws {@code buckets}, in the order given.
     *
     * @param cmd command buffer to record to
     * @param vp viewport being rendered
     * @param buckets non-empty buckets of the nodes given, valid only during this call
     */
    protected abstract void renderBuckets(CommandBuffer cmd, ViewPort vp, List<RenderBucket<K>> buckets);

    /**
     * Selects the nodes carrying this technique's tag and a mesh.
     */
    @Override
    public boolean select(int node) {
        return scene.hasTag(tag, node) && scene.hasMesh(node);
    }

    /**
     * Binds the pipeline of {@code key}, creating it the first time the key is bound.
     *
     * @param cmd command buffer to record to
     * @param key pipeline key
     */
    protected void bindPipeline(CommandBuffer cmd, PipelineKey key) {
        cmd.cmdBindPipeline(pipelineCache.computeIfAbsent(key, k -> layout.createGraphicsPipeline(shader.getModules().values(), k)));
    }

    /**
     * Draws {@code instanceCount} instances of the mesh of {@code key}, at its LOD, with the
     * bound pipeline.
     *
     * @param cmd command buffer to record to
     * @param key key of the draw
     * @param instanceCount number of instances to draw
     */
    protected void draw(CommandBuffer cmd, RenderKey key, int instanceCount) {
        shader.draw(cmd, key.getMesh(), nullVertexBuffer, key.getLod(), instanceCount);
    }

    /**
     * Selects the LOD of its mesh {@code node} is drawn with, using the node's
     * {@link LodSelectorType LOD selector}, or the mesh's {@link Mesh#getLodSelector() default
     * selector} if the node has none, and the node's world bounds. Nodes with neither selector,
     * and meshes without an index buffer, draw LOD 0. Only valid while {@link #createRenderKey
     * creating render keys}.
     *
     * @param node node id
     * @param mesh mesh of the node
     * @return LOD to draw
     */
    protected int selectLod(int node, Mesh mesh) {
        IdxBuffer indices = mesh.getIndexBuffer();
        if (indices == null || indices.getNumLodLevels() == 1) {
            return 0;
        }
        LodSelector selector = scene.getProperty(LodSelectorType.class, node, mesh.getLodSelector());
        if (selector == null) {
            return 0;
        }
        // the world bounds include the node's children, which a node drawing its own mesh rarely has
        lodContext.setBounds(scene.getWorldBounds(node, tempBounds));
        return selector.select(indices, lodContext);
    }

    @Override
    public void tagAdded(Scene scene, int node, String tag) {}

    @Override
    public void tagRemoved(Scene scene, int node, String tag) {}

    /**
     * Sets a number of LODs to offset every node's selected LOD by, e.g. positive to draw coarser
     * LODs at a lower quality setting (see {@link LodContext#setLodBias}).
     *
     * @param lodBias LOD offset (default 0)
     */
    public void setLodBias(int lodBias) {
        lodContext.setLodBias(lodBias);
    }

    public int getLodBias() {
        return lodContext.getLodBias();
    }

    /**
     * @return tag of the nodes this technique renders
     */
    public String getTag() {
        return tag;
    }

}
