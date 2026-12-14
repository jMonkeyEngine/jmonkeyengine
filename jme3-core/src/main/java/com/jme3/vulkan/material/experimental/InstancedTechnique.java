package com.jme3.vulkan.material.experimental;

import com.jme3.anim.SkinningControl;
import com.jme3.backend.Engine;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector2i;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructLayout;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.BoneMatrices;
import com.jme3.vulkan.scene.properties.LodSelectorType;
import com.jme3.vulkan.shadergen.DescriptorGlobal;
import com.jme3.vulkan.shadergen.impl.InstancedShader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Base of techniques drawing their nodes instanced with an {@link InstancedShader}.
 * <p>
 * Nodes are grouped by pipeline key, then {@link #getDescriptorKey descriptor key}, then mesh,
 * then LOD, and each group is drawn with one instanced draw call. Unless their bucket
 * {@link com.jme3.vulkan.render.Bucket#preservesOrder(ViewPort, int) preserves order}, the nodes
 * are first stably sorted into their groups, which are ordered by where their first node was in
 * the bucket's order, and keep the bucket's order within each group; otherwise only consecutive
 * nodes of a group are drawn together. Each node's world matrix, material slot and first bone are
 * written to buffers the shader reads by instance, so instances keep their own transform, material
 * and skeleton, and are still culled individually. Nodes only need to share a mesh to be
 * instanced, e.g. by {@link Scene#setMeshInheritMode pushing} it from a common parent.
 * <p>
 * Nodes draw the LOD of their mesh's index buffer selected, per viewport, by their
 * {@link LodSelectorType LOD selector}, or else by their mesh's
 * {@link Mesh#getLodSelector() default selector}; nodes with neither draw LOD 0.
 * <p>
 * Subclasses give the material pipe their materials are written with, and may override the hooks:
 * {@link #specialize}, {@link #getDescriptorKey}, {@link #setDescriptors} and {@link #prepareDraw}.
 *
 * @param <S> shader type
 */
public abstract class InstancedTechnique <S extends InstancedShader> extends AbstractShadingTechnique<S> {

    /**
     * Key of the descriptor sets every run is drawn with unless {@link #getDescriptorKey}
     * is overridden.
     */
    protected static final Object DESCRIPTOR_KEY = new Object();

    /**
     * The values pushed before each draw. Set by {@link #render}, except for any a subclass
     * reads, such as the shadow pass, which it sets in {@link #prepareDraw}.
     */
    protected final InstancedShader.DrawConstants constants = MemoryAllocator.malloc(new InstancedShader.DrawConstants());
    private final StructPipe<?> materials;
    private final InstanceBuffer<WorldMatrix> worldMatrices;
    private final InstanceBuffer<InstanceIndices> instanceIndices;
    private final Matrix4f tempWorld = new Matrix4f();

    // the distinct values of each grouping key among the nodes being rendered, by group id; ids
    // are assigned in the order values are first met, so groups keep the bucket's order of their
    // first nodes
    private final Map<PipelineKey, Integer> pipelineIds = new HashMap<>();
    private final List<PipelineKey> pipelines = new ArrayList<>();
    private final Map<Object, Integer> descriptorKeyIds = new HashMap<>();
    private final List<Object> descriptorKeys = new ArrayList<>();
    private final Map<Mesh, Integer> meshIds = new IdentityHashMap<>();
    private final List<Mesh> meshes = new ArrayList<>();
    // GROUP_KEYS ints per node id: pipeline, descriptor key and mesh ids, then the LOD
    private static final int GROUP_KEYS = 4;
    private int[] groupKeys = new int[0];

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param shader shader to render with, not yet compiled
     * @param tag tag of the nodes to render
     * @param memberCount number of nodes the instance buffers initially have room for
     * @param descriptorKeyCount number of {@link #getDescriptorKey descriptor keys} to allocate
     *                           descriptor sets for
     * @param materials pipe of the nodes' materials, laid out std430 as the shader reads them; see
     *                  {@link #materialPipe}
     */
    protected InstancedTechnique(Scene scene, Engine engine, FrameCycle frames, S shader, String tag,
                                 int memberCount, int descriptorKeyCount, StructPipe<?> materials) {
        super(scene, engine, frames, shader, tag, descriptorKeyCount);
        this.materials = materials;
        worldMatrices = new InstanceBuffer<>(engine, frames, new WorldMatrix(), memberCount);
        instanceIndices = new InstanceBuffer<>(engine, frames, new InstanceIndices(), memberCount);
    }

    /**
     * Gets the scene's material pipe of type {@code type}, creating it if the scene has none: an
     * std430 storage buffer of {@code struct}s, which techniques sharing the pipe type share.
     *
     * @param scene scene the pipe belongs to
     * @param engine engine to create the material buffer with
     * @param memberCount number of materials the buffer initially has room for
     * @param type pipe type
     * @param struct material struct, which determines the layout
     * @param factory creates the pipe over the material list
     * @return the scene's pipe of {@code type}
     */
    protected static <T extends Struct, P extends StructPipe<T>> P materialPipe(Scene scene, Engine engine, int memberCount,
            Class<P> type, T struct, BiFunction<Scene, StructList<T>, P> factory) {
        return scene.getComponent(type, s -> {
            StructList<T> list = new StructList<>(struct, memberCount,
                    bytes -> engine.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Storage));
            list.setupLayout(StructLayout.std430);
            return factory.apply(s, list);
        });
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {
        RenderList.Section sect = take(nodes);
        if (sect.isEmpty()) {
            return;
        }
        try {
            computeGroupKeys(vp, sect);
            if (canReorder(vp, sect)) {
                // stable, so each group keeps the bucket's order
                sect.sort(this::compareGroups);
            }
            // every instance is written before any draw, since a material slot acquired here may
            // grow the material buffer, which replaces it
            int firstInstance = writeInstances(sect);
            materials.getArray().getBuffer().flushCache();
            constants.viewProjection.set(vp.getCamera().getViewProjectionMatrix());
            drawGroups(cmd, vp, sect, firstInstance);
        } finally {
            // keys are not kept past the frame, so meshes and textures are not held on to
            clearGroups();
        }
    }

    /**
     * Sets the shader's specialization constants for {@code node}, before its pipeline key is
     * created. The skinning constant is already set. Every constant that can differ between
     * nodes must be set, since values are kept from the previous node.
     *
     * @param vp viewport rendering the node
     * @param node node id
     */
    protected void specialize(ViewPort vp, int node) {}

    /**
     * Gets the key of the descriptor sets {@code node} is drawn with. Nodes needing different
     * descriptors, such as different textures, need different keys, which also keeps them out of
     * each other's draws. Called for every node rendered, so it should be cheap.
     *
     * @param vp viewport being rendered
     * @param node node id
     * @return descriptor key, compared with {@code equals}; {@link #DESCRIPTOR_KEY} unless overridden
     */
    protected Object getDescriptorKey(ViewPort vp, int node) {
        return DESCRIPTOR_KEY;
    }

    /**
     * Assigns the resources of the descriptor sets of {@code key}. Called before a draw whenever
     * its key differs from the previous draw's, so the resources may only depend on what the key
     * tells apart. Resources the shader's entry points do not use are skipped by
     * {@link #setIfUsed}.
     *
     * @param vp viewport being rendered
     * @param key {@link #getDescriptorKey descriptor key} of the run
     * @param node a node drawn with {@code key}
     */
    protected void setDescriptors(ViewPort vp, Object key, int node) {
        setIfUsed(shader.getWorldMatrices(), key, worldMatrices);
        setIfUsed(shader.getInstanceIndices(), key, instanceIndices);
        setIfUsed(shader.getMaterials(), key, materials.getArray());
        setIfUsed(shader.getBoneMatrices(), key, SkinningControl.getBoneMatrixBuffer(engine));
    }

    /**
     * Called before each instanced draw, after its pipeline is bound and before the
     * {@link #constants} are pushed, e.g. to set more of them or dynamic state.
     *
     * @param cmd command buffer being recorded
     * @param vp viewport being rendered
     */
    protected void prepareDraw(CommandBuffer cmd, ViewPort vp) {}

    /**
     * Assigns {@code resource} to {@code g} for {@code key}, if the shader uses {@code g}.
     */
    protected void setIfUsed(DescriptorGlobal<?> g, Object key, Object resource) {
        if (shader.getBinding(g) >= 0) {
            g.set(key, resource);
        }
    }

    @Override
    protected PipelineKey createPipelineKey(ViewPort vp, int node) {
        shader.getSkinning().set(scene.getProperty(BoneMatrices.class, node, Vector2i.ZERO).y > 0);
        specialize(vp, node);
        return super.createPipelineKey(vp, node);
    }

    /**
     * Reserves an instance per node of {@code nodes} and writes each node's world matrix,
     * material slot and first bone. The instance of the node at index {@code i} is the returned
     * first instance plus {@code i}.
     *
     * @return index of the first instance reserved
     */
    private int writeInstances(RenderList.Section nodes) {
        int count = nodes.size();
        int firstInstance = worldMatrices.reserve(count);
        if (instanceIndices.reserve(count) != firstInstance) {
            throw new IllegalStateException("Instance buffers are out of step.");
        }
        for (int i = 0; i < count; i++) {
            int node = nodes.get(i);
            int instance = firstInstance + i;
            worldMatrices.get(instance).matrix.set(scene.getWorldMatrix(node, tempWorld));
            InstanceIndices indices = instanceIndices.get(instance);
            indices.material.set(materials.getSlot(node));
            indices.firstBone.set(scene.getProperty(BoneMatrices.class, node, Vector2i.ZERO).x);
        }
        worldMatrices.flush();
        instanceIndices.flush();
        return firstInstance;
    }

    /**
     * Computes the grouping keys of every node of {@code nodes}.
     */
    private void computeGroupKeys(ViewPort vp, RenderList.Section nodes) {
        int count = nodes.size();
        int maxNode = 0;
        for (int i = 0; i < count; i++) {
            maxNode = Math.max(maxNode, nodes.get(i));
        }
        int length = (maxNode + 1) * GROUP_KEYS;
        if (groupKeys.length < length) {
            groupKeys = new int[Math.max(length, groupKeys.length * 2)];
        }
        beginLodSelection(vp);
        for (int i = 0; i < count; i++) {
            int node = nodes.get(i);
            Mesh mesh = scene.getMesh(node);
            int k = node * GROUP_KEYS;
            groupKeys[k] = groupId(pipelineIds, pipelines, createPipelineKey(vp, node));
            groupKeys[k + 1] = groupId(descriptorKeyIds, descriptorKeys, getDescriptorKey(vp, node));
            groupKeys[k + 2] = groupId(meshIds, meshes, mesh);
            groupKeys[k + 3] = selectLod(node, mesh);
        }
    }

    private static <T> int groupId(Map<T, Integer> ids, List<T> values, T value) {
        Integer id = ids.get(value);
        if (id == null) {
            id = values.size();
            ids.put(value, id);
            values.add(value);
        }
        return id;
    }

    /**
     * Orders nodes by pipeline, then descriptor key, then mesh, then LOD: the most expensive
     * state to change first.
     */
    private int compareGroups(int a, int b) {
        int ka = a * GROUP_KEYS, kb = b * GROUP_KEYS;
        for (int i = 0; i < GROUP_KEYS; i++) {
            int c = Integer.compare(groupKeys[ka + i], groupKeys[kb + i]);
            if (c != 0) {
                return c;
            }
        }
        return 0;
    }

    /**
     * Draws each run of consecutive nodes of the same group with one instanced draw call, binding
     * pipelines and assigning descriptors only when they change.
     */
    private void drawGroups(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes, int firstInstance) {
        int count = nodes.size();
        int boundPipeline = -1;
        int assignedDescriptors = -1;
        for (int start = 0, end; start < count; start = end) {
            int node = nodes.get(start);
            for (end = start + 1; end < count && compareGroups(node, nodes.get(end)) == 0; end++);
            int k = node * GROUP_KEYS;
            if (groupKeys[k] != boundPipeline) {
                boundPipeline = groupKeys[k];
                bindPipeline(cmd, pipelines.get(boundPipeline));
            }
            Object descriptorKey = descriptorKeys.get(groupKeys[k + 1]);
            if (groupKeys[k + 1] != assignedDescriptors) {
                assignedDescriptors = groupKeys[k + 1];
                setDescriptors(vp, descriptorKey, node);
            }
            prepareDraw(cmd, vp);
            constants.firstInstance.set(firstInstance + start);
            shader.getConstants().set(cmd, constants.cache().getBytes());
            shader.bindDescriptors(cmd, descriptorKey);
            draw(cmd, meshes.get(groupKeys[k + 2]), groupKeys[k + 3], end - start);
        }
    }

    private void clearGroups() {
        pipelineIds.clear();
        pipelines.clear();
        descriptorKeyIds.clear();
        descriptorKeys.clear();
        meshIds.clear();
        meshes.clear();
    }

    private static class WorldMatrix extends Struct {
        final Field<Matrix4f> matrix = add(new Field<>(new Matrix4f()));
    }

    /**
     * The indices of an instance's material and first bone, read by the shader as an ivec2.
     */
    private static class InstanceIndices extends Struct {
        final Field<Integer> material = add(new Field<>(0));
        final Field<Integer> firstBone = add(new Field<>(0));
    }

}
