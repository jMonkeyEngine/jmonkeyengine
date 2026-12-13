package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.bounding.BoundingBox;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.util.destruction.Destructor;
import com.jme3.util.struct.Struct;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.IdxBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.mesh.lod.LodContext;
import com.jme3.vulkan.mesh.lod.LodSelector;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.graphics.GraphicsPipeline;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.LodSelectorType;
import com.jme3.vulkan.shadergen.Shader;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Base of {@link ShadingTechnique techniques} that render the nodes carrying a tag with a single
 * generated {@link Shader}. It compiles the shader, creates its pipeline layout, and caches a
 * pipeline per {@link PipelineKey}. Meshes are drawn with a zero-filled null vertex buffer bound for
 * every vertex attribute they lack, so meshes with the same buffer layouts share a pipeline whatever
 * attributes they lack.
 *
 * @param <S> shader type
 */
public abstract class AbstractShadingTechnique <S extends Shader> implements ShadingTechnique {

    /**
     * Size of the zero buffer bound for missing vertex attributes: one 16-byte element, more than
     * the 4 bytes each null attribute reads.
     */
    private static final int NULL_VERTEX_BUFFER_SIZE = 16;

    protected final Scene scene;
    protected final Engine engine;
    protected final S shader;
    protected final PipelineLayout layout;
    private final String tag;
    // read by every vertex attribute a mesh lacks; null attributes read 4 bytes at offset zero
    private final GpuBuffer nullVertexBuffer;
    private final Map<PipelineKey, GraphicsPipeline> pipelineCache = new HashMap<>();
    private final LodContext lodContext = new LodContext();
    private final BoundingBox tempBounds = new BoundingBox();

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
        layout = engine.createPipelineLayout(shader.getSetLayouts(), shader.getPushConstantRanges());
        nullVertexBuffer = engine.createBuffer(BufferType.Streaming, NULL_VERTEX_BUFFER_SIZE, GpuBuffer.Role.Vertex);
        MemoryUtil.memSet(nullVertexBuffer.cache().getAddress(), 0, NULL_VERTEX_BUFFER_SIZE);
        nullVertexBuffer.flushCache();
        scene.addTagListener(tag, this);
    }

    /**
     * Takes the nodes this technique renders out of {@code nodes}: those carrying its tag and a mesh.
     *
     * @param nodes nodes to take from
     * @return section of the nodes taken, in their original order
     */
    protected RenderList.Section take(RenderList.Section nodes) {
        return nodes.partition(n -> scene.hasTag(tag, n) && scene.hasMesh(n));
    }

    /**
     * Creates the key of the pipeline {@code node} is rendered with in {@code vp}, using the
     * shader's current specialization values.
     *
     * @param vp viewport rendering the node
     * @param node node id
     * @return pipeline key
     */
    protected PipelineKey createPipelineKey(ViewPort vp, int node) {
        PipelineKey key = PipelineKey.create(scene.getNode(node), shader.getVertexAttributeLocations()::get,
                shader.getNullAttributeFormats());
        key.setPushConstants(layout.getPushConstantRanges());
        key.setSpecialization(shader.getSpecializationConstants());
        key.setAttachments(vp.getOutputFrameBuffer());
        return key;
    }

    /**
     * Binds the pipeline of {@code key}, creating it the first time the key is bound.
     *
     * @param cmd command buffer to record to
     * @param key pipeline key
     */
    protected void bindPipeline(CommandBuffer cmd, PipelineKey key) {
        cmd.cmdBindPipeline(pipelineCache.computeIfAbsent(key, k -> new GraphicsPipeline(layout, shader.getModules().values(), k)));
    }

    /**
     * Draws {@code mesh} with the bound pipeline.
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     */
    protected void draw(CommandBuffer cmd, Mesh mesh) {
        shader.draw(cmd, mesh, nullVertexBuffer);
    }

    /**
     * Draws {@code instanceCount} instances of {@code mesh} with the bound pipeline.
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     * @param instanceCount number of instances to draw
     */
    protected void draw(CommandBuffer cmd, Mesh mesh, int instanceCount) {
        shader.draw(cmd, mesh, nullVertexBuffer, instanceCount);
    }

    /**
     * Draws {@code instanceCount} instances of {@code lod} of {@code mesh} with the bound pipeline.
     *
     * @param cmd command buffer to record to
     * @param mesh mesh to draw
     * @param lod LOD of the mesh's index buffer to draw; ignored if it has none
     * @param instanceCount number of instances to draw
     */
    protected void draw(CommandBuffer cmd, Mesh mesh, int lod, int instanceCount) {
        shader.draw(cmd, mesh, nullVertexBuffer, lod, instanceCount);
    }

    /**
     * Prepares {@link #selectLod LOD selection} for rendering {@code vp}. Called by
     * {@link #drawInstanced}.
     *
     * @param vp viewport about to be rendered
     */
    protected void beginLodSelection(ViewPort vp) {
        lodContext.setViewPort(vp);
    }

    /**
     * Selects the LOD of its mesh {@code node} is drawn with, using the node's
     * {@link LodSelectorType LOD selector}, or the mesh's {@link Mesh#getLodSelector() default
     * selector} if the node has none, and the node's world bounds. Nodes with neither selector,
     * and meshes without an index buffer, draw LOD 0. {@link #beginLodSelection} must have been called for
     * the viewport being rendered.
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

    /**
     * Reserves an instance per node of {@code nodes} in every buffer of {@code buffers}, has
     * {@code writer} write each node's instance, then flushes the buffers. Instances are reserved
     * in the order of {@code nodes}, so the instance of the node at index {@code i} is the returned
     * first instance plus {@code i}.
     *
     * @param nodes nodes to write instances of
     * @param writer writes a node's elements of the instance buffers
     * @param buffers instance buffers to reserve in; the same instance index refers to the same
     *                node in every buffer
     * @return index of the first instance reserved
     */
    protected int writeInstances(RenderList.Section nodes, InstanceWriter writer, InstanceBuffer<?>... buffers) {
        int count = nodes.size();
        int firstInstance = -1;
        for (InstanceBuffer<?> b : buffers) {
            int first = b.reserve(count);
            if (firstInstance >= 0 && first != firstInstance) {
                throw new IllegalStateException("Instance buffers are out of step.");
            }
            firstInstance = first;
        }
        for (int i = 0; i < count; i++) {
            writer.write(nodes.get(i), firstInstance + i);
        }
        for (InstanceBuffer<?> b : buffers) {
            b.flush();
        }
        return firstInstance;
    }

    /**
     * Draws {@code nodes} instanced: each run of consecutive nodes that render the same mesh at
     * the same {@link #selectLod LOD} with an equal {@link #createPipelineKey pipeline key} is
     * drawn with one instanced draw call, which keeps the order of {@code nodes}. Before each draw, the run's pipeline is bound and
     * {@code beforeDraw} is given the index of the run's first instance, e.g. to push it to the
     * shader and bind descriptors.
     *
     * @param cmd command buffer to record to
     * @param vp viewport rendering the nodes
     * @param nodes nodes to draw, whose instances were {@link #writeInstances written} in this order
     * @param firstInstance index of the instance of the first node in {@code nodes}
     * @param beforeDraw called with the first instance of each run before the run is drawn
     */
    protected void drawInstanced(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes, int firstInstance, IntConsumer beforeDraw) {
        int count = nodes.size();
        if (count == 0) {
            return;
        }
        beginLodSelection(vp);
        int first = nodes.get(0);
        Mesh nextMesh = scene.getMesh(first);
        int nextLod = selectLod(first, nextMesh);
        PipelineKey key = createPipelineKey(vp, first);
        for (int start = 0, end; start < count; start = end) {
            Mesh mesh = nextMesh;
            int lod = nextLod;
            PipelineKey next = null;
            for (end = start + 1; end < count; end++) {
                int node = nodes.get(end);
                nextMesh = scene.getMesh(node);
                nextLod = selectLod(node, nextMesh);
                next = createPipelineKey(vp, node);
                if (nextMesh != mesh || nextLod != lod || !next.equals(key)) {
                    break;
                }
            }
            bindPipeline(cmd, key);
            beforeDraw.accept(firstInstance + start);
            draw(cmd, mesh, lod, end - start);
            key = next;
        }
    }

    /**
     * Binds {@code struct} to host memory of its size, e.g. for push constant values, which is
     * freed once the struct is no longer reachable.
     *
     * @param struct struct with its layout set up
     * @return {@code struct}
     * @param <T> struct type
     */
    protected static <T extends Struct> T bindToHostMemory(T struct) {
        ByteBuffer data = MemoryUtil.memAlloc(struct.size());
        struct.bind(new DataBuffer(data));
        Destructor.run(data, () -> MemoryUtil.memFree(data));
        return struct;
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

    /**
     * Writes a node's per-instance data.
     */
    @FunctionalInterface
    protected interface InstanceWriter {

        /**
         * @param node node id
         * @param instance index of the node's instance in the instance buffers
         */
        void write(int node, int instance);

    }

}
