package com.jme3.material;

import com.jme3.backend.Engine;
import com.jme3.backend.FrameCycle;
import com.jme3.bounding.BoundingBox;
import com.jme3.buffer.BufferType;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.Commands;
import com.jme3.mesh.IdxBuffer;
import com.jme3.mesh.Mesh;
import com.jme3.mesh.lod.LodContext;
import com.jme3.mesh.lod.LodSelector;
import com.jme3.pipeline.Pipeline;
import com.jme3.pipeline.PipelineLayout;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.camera.ViewPort;
import com.jme3.scene.Bucket;
import com.jme3.scene.Node;
import com.jme3.scene.RenderList;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.LodSelectorType;
import com.jme3.scene.properties.Property;
import com.jme3.shader.Shader;
import org.lwjgl.system.MemoryUtil;

import java.util.*;

/**
 * Base of {@link ShadingTechnique techniques} that render the nodes carrying a tag with a single
 * generated {@link Shader}. It compiles the shader, creates its pipeline layout, and caches a
 * pipeline per {@link PipelineKey}. Meshes are drawn with a zero-filled null vertex buffer bound for
 * every vertex attribute they lack, so meshes with the same buffer layouts share a pipeline whatever
 * attributes they lack.
 * <p>
 * Rendering puts each node given in a {@link RenderBucket} by the {@link RenderKey}
 * {@link #createRenderKey created} for it, so nodes with equal keys share one, and hands the
 * buckets to {@link #renderBuckets}. Keys are kept in the scene's {@link RenderKeyCache}, one table
 * per {@link #getKeyContext key context}, and a node's key is only created again once it is
 * invalidated: when the node's mesh changes, when a property type {@link #watchProperties watched}
 * by a technique changes for it, or when its LOD changes. Buckets are in the order of their first node, except that
 * buckets with equal pipelines are put next to each other; the nodes of a bucket keep the order
 * given. A {@link Bucket} that needs its nodes drawn in a strict order hands
 * them over one at a time.
 *
 * @param <S> shader type
 */
public abstract class AbstractShadingTechnique <S extends Shader> implements ShadingTechnique {

    /** Scene rendered. */
    protected final Scene scene;
    /** Engine creating the technique's resources. */
    protected final Engine engine;
    /** Shader rendered with. */
    protected final S shader;
    /** Pipeline layout of the shader. */
    protected final PipelineLayout layout;
    private final String tag;
    // read by every vertex attribute a mesh lacks; null attributes read 4 bytes at offset zero
    private final GpuBuffer nullVertexBuffer;
    private final Map<PipelineKey, Pipeline> pipelineCache = new HashMap<>();
    private final RenderKeyCache keyCache;
    // the table of keys of each key context, and the render call each was last used by
    private final Map<Object, ContextKeys> keyTables = new HashMap<>();
    private long renderCalls;
    private final LodContext lodContext = new LodContext();
    private final BoundingBox tempBounds = new BoundingBox();

    // the buckets being rendered, and every bucket created, to reuse
    private final List<RenderBucket> buckets = new ArrayList<>();
    private final List<RenderBucket> bucketPool = new ArrayList<>();
    private final Map<RenderKey, RenderBucket> bucketsByKey = new HashMap<>();
    // index of the first bucket with each pipeline, which orders the buckets with that pipeline
    private final Map<PipelineKey, Integer> pipelineOrder = new HashMap<>();
    private final Comparator<RenderBucket> byPipeline =
            Comparator.comparingInt(b -> pipelineOrder.get(b.getKey().getPipeline()));

    /**
     * Compiles {@code shader} and listens for {@code tag} in {@code scene}.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param shader shader to render with, not yet compiled
     * @param tag tag of the nodes to render
     * @param descriptorKeyCount number of different keys each descriptor set of the shader is
     *                           allocated for, i.e. the most different parts any one set has
     *                           among the {@link RenderKey render keys} drawn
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
        try (Commands.Session session = Commands.acquire()) {
            nullVertexBuffer.flushCache(session.get());
        }
        keyCache = RenderKeyCache.get(scene);
        for (Class<? extends Property<?>> p : PipelineKey.NODE_PROPERTIES) {
            keyCache.watch(p);
        }
        scene.addTagListener(tag, this);
    }

    /**
     * Has the render keys of a node created again whenever its value of any of {@code types}
     * changes, for the property types that {@link #createRenderKey} or {@link #configureKey} read
     * the values of. Subclasses call this, e.g. from their constructor, for each property type
     * they read; the {@link PipelineKey#NODE_PROPERTIES pipeline key's} are watched already.
     *
     * @param types property types render keys are made from
     */
    @SafeVarargs
    protected final void watchProperties(Class<? extends Property<?>>... types) {
        for (Class<? extends Property<?>> t : types) {
            keyCache.watch(t);
        }
    }

    /**
     * Like {@link #watchProperties}, but for property types only checked for presence, e.g. with
     * {@link Scene#hasProperty}: keys are only created again when a node gains or loses a value.
     *
     * @param types property types whose presence render keys depend on
     */
    @SafeVarargs
    protected final void watchPresence(Class<? extends Property<?>>... types) {
        for (Class<? extends Property<?>> t : types) {
            keyCache.watchPresence(t);
        }
    }

    /**
     * Gets what the render keys made for nodes rendered by {@code vp} depend on besides the nodes:
     * keys are cached separately for each different context, so everything
     * {@link #createRenderKey} and {@link #configureKey} read from {@code vp} or from outside the
     * scene must tell contexts apart. By default, the viewport itself and the formats of its output
     * frame buffer. Overrides should combine their own state with this method's result of their
     * superclass, e.g. in a list. Called once per {@link #render render} call.
     *
     * @param vp viewport being rendered
     * @return context of the keys, compared with {@code equals}
     */
    protected Object getKeyContext(ViewPort vp) {
        return List.of(vp, PipelineKey.attachmentsOf(vp.getOutputFrameBuffer()));
    }

    /**
     * Discards every render key this technique cached, e.g. after a change to state its keys are
     * made from that no {@link #getKeyContext key context} tells apart.
     */
    public void invalidateKeys() {
        for (ContextKeys c : keyTables.values()) {
            keyCache.removeTable(c.table);
        }
        keyTables.clear();
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {
        if (nodes.isEmpty()) {
            return;
        }
        try {
            lodContext.applyViewPort(vp);
            RenderKeyCache.Table keys = keyTable(vp);
            for (int i = 0, n = nodes.size(); i < n; i++) {
                int node = nodes.get(i);
                RenderKey key = keys.get(node);
                // the LOD is selected every frame, since it depends on the camera
                if (key == null || key.getLod() != selectLod(node, key.getMesh())) {
                    key = createRenderKey(vp, node);
                    configureKey(vp, node, key);
                    key.seal();
                    key = keys.put(node, key);
                }
                bucketOf(key).add(node);
            }
            // stable, so buckets with the same pipeline keep the order they were created in
            buckets.sort(byPipeline);
            renderBuckets(cmd, vp, buckets);
        } finally {
            for (RenderBucket b : buckets) {
                b.reset(null);
            }
            buckets.clear();
            bucketsByKey.clear();
            pipelineOrder.clear();
        }
    }

    /**
     * Gets the table of keys of the {@link #getKeyContext key context} of {@code vp}, creating it
     * if needed. Tables not used by the last {@value #KEY_TABLE_LIFETIME} render calls are
     * discarded, so contexts no longer rendered don't keep their keys' meshes and textures.
     */
    private RenderKeyCache.Table keyTable(ViewPort vp) {
        long call = ++renderCalls;
        if (call % KEY_TABLE_LIFETIME == 0) {
            keyTables.values().removeIf(c -> {
                boolean stale = call - c.lastUsed > KEY_TABLE_LIFETIME;
                if (stale) {
                    keyCache.removeTable(c.table);
                }
                return stale;
            });
        }
        ContextKeys c = keyTables.computeIfAbsent(getKeyContext(vp), k -> new ContextKeys(keyCache.createTable()));
        c.lastUsed = call;
        return c.table;
    }

    /**
     * Gets the bucket of the nodes with {@code key}, creating it if needed.
     */
    private RenderBucket bucketOf(RenderKey key) {
        RenderBucket bucket = bucketsByKey.get(key);
        if (bucket == null) {
            if (bucketPool.size() == buckets.size()) {
                bucketPool.add(new RenderBucket());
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
     * {@link PipelineKey#create(Node, Shader, PipelineLayout,
     * FrameBuffer) created} for it, its mesh, the LOD
     * {@link #selectLod selected} for it and whatever else its draw depends on, such as textures.
     * The key is then {@link #configureKey configured} and sealed. Nodes with equal keys are drawn
     * together.
     * <p>
     * The key is cached, so it may only depend on the node's mesh, the property types
     * {@link #watchProperties watched}, the LOD selected and the {@link #getKeyContext key context}
     * of {@code vp}.
     *
     * @param vp viewport rendering the node
     * @param node node id, of a node {@link #select selected} by this technique
     * @return render key
     */
    protected abstract RenderKey createRenderKey(ViewPort vp, int node);

    /**
     * Configures {@code node}'s render key while it is open, before it is sealed and bucketed:
     * {@link RenderKey#specialize sets the specialization constants} the node's pipeline
     * needs, and changes the key's {@link RenderKey#getPipeline() pipeline key}, e.g. for a pass's
     * render state. Constants not set keep the default their shader declared. Overrides should
     * call this method of their superclass. Like {@link #createRenderKey}, it may only read what
     * the cached key may depend on.
     *
     * @param vp viewport rendering the node
     * @param node node id, of a node {@link #select selected} by this technique
     * @param key open render key {@link #createRenderKey created} for the node
     */
    protected void configureKey(ViewPort vp, int node, RenderKey key) {}

    /**
     * Draws {@code buckets}, in the order given.
     *
     * @param cmd command buffer to record to
     * @param vp viewport being rendered
     * @param buckets non-empty buckets of the nodes given, valid only during this call
     */
    protected abstract void renderBuckets(CommandBuffer cmd, ViewPort vp, List<RenderBucket> buckets);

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

    /**
     * Returns the LOD bias.
     *
     * @return LOD bias
     */
    public int getLodBias() {
        return lodContext.getLodBias();
    }

    /**
     * Returns the tag.
     *
     * @return tag of the nodes this technique renders
     */
    public String getTag() {
        return tag;
    }

    private static final int KEY_TABLE_LIFETIME = 1024;

    private static final class ContextKeys {

        private final RenderKeyCache.Table table;
        private long lastUsed;

        private ContextKeys(RenderKeyCache.Table table) {
            this.table = table;
        }

    }

}
