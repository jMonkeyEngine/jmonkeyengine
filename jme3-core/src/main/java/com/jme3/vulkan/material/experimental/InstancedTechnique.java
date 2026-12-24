package com.jme3.vulkan.material.experimental;

import com.jme3.anim.SkinningControl;
import com.jme3.backend.Engine;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector2i;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.Std430Struct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.BoneMatrices;
import com.jme3.vulkan.scene.properties.LodSelectorType;
import com.jme3.vulkan.shadergen.DescriptorGlobal;
import com.jme3.vulkan.shadergen.impl.InstancedShader;

import java.util.List;
import java.util.function.BiFunction;

/**
 * Base of techniques drawing their nodes instanced with an {@link InstancedShader}.
 * <p>
 * Each {@link RenderBucket} is drawn with one instanced draw call. Each node's world matrix,
 * material slot and first bone are written to buffers the shader reads by instance, so instances
 * keep their own transform, material and skeleton, and are still culled individually. Nodes only
 * need equal {@link RenderKey render keys} to be instanced, e.g. by sharing a mesh
 * {@link Scene#setMeshInheritMode pushed} from a common parent.
 * <p>
 * Nodes draw the LOD of their mesh's index buffer selected, per viewport, by their
 * {@link LodSelectorType LOD selector}, or else by their mesh's
 * {@link Mesh#getLodSelector() default selector}; nodes with neither draw LOD 0.
 *
 * @param <S> shader type
 * @param <K> render key type
 */
public abstract class InstancedTechnique <S extends InstancedShader, K extends RenderKey> extends AbstractShadingTechnique<S, K> {

    /**
     * The values pushed before each draw, {@link InstancedShader#createConstants() created} by
     * the shader. Set by {@link #renderBuckets}, except for any a subclass of
     * {@link InstancedShader.DrawConstants} adds, which the technique sets in {@link #prepareDraw}.
     */
    protected final InstancedShader.DrawConstants constants = MemoryAllocator.malloc(shader.createConstants());
    private final StructPipe<?> materials;
    private final InstanceBuffer<WorldMatrix> worldMatrices;
    private final InstanceBuffer<InstanceIndices> instanceIndices;
    private final Matrix4f tempWorld = new Matrix4f();


    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param shader shader to render with, not yet compiled
     * @param tag tag of the nodes to render
     * @param memberCount number of nodes the instance buffers initially have room for
     * @param descriptorKeyCount number of different keys each descriptor set is allocated for
     * @param materials pipe of the nodes' materials, laid out std430 as the shader reads them; see
     *                  {@link #materialPipe}
     */
    protected InstancedTechnique(Scene scene, Engine engine, FrameCycle frames, S shader, String tag,
                                 int memberCount, int descriptorKeyCount, StructPipe<?> materials) {
        super(scene, engine, frames, shader, tag, descriptorKeyCount);
        this.materials = materials;
        worldMatrices = new InstanceBuffer<>(engine, frames, new WorldMatrix(), memberCount);
        instanceIndices = new InstanceBuffer<>(engine, frames, new InstanceIndices(), memberCount);
        watchProperties(BoneMatrices.class);
    }

    /**
     * Gets the scene's material pipe of type {@code type}, creating it if the scene has none: an
     * std430 storage buffer of {@code struct}s, which techniques sharing the pipe type share.
     *
     * @param scene scene the pipe belongs to
     * @param allocator allocator to create the material buffer with
     * @param memberCount number of materials the buffer initially has room for
     * @param type pipe type
     * @param struct material struct, which determines the layout
     * @param factory creates the pipe over the material list
     * @return the scene's pipe of {@code type}
     */
    protected static <T extends Struct, P extends StructPipe<T>> P materialPipe(Scene scene, MemoryAllocator allocator, int memberCount,
            Class<P> type, T struct, BiFunction<Scene, StructList<T>, P> factory) {
        return scene.getComponent(type, s -> {
            StructList<T> list = StructArray.listStd430(struct, memberCount,
                    bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Storage));
            return factory.apply(s, list);
        });
    }

    @Override
    protected void renderBuckets(CommandBuffer cmd, ViewPort vp, List<RenderBucket<K>> buckets) {
        // every instance is written before any draw, since a material slot acquired here may grow
        // the material buffer, which replaces it
        int instance = writeInstances(cmd, buckets);
        materials.getArray().getBuffer().flushCache(cmd);
        constants.viewProjection.set(vp.getCamera().getViewProjectionMatrix());
        constants.cameraPosition.set(vp.getCamera().getLocation());
        PipelineKey boundPipeline = null;
        Object assignedDescriptors = null;
        for (RenderBucket<K> bucket : buckets) {
            K key = bucket.getKey();
            if (!key.getPipeline().equals(boundPipeline)) {
                boundPipeline = key.getPipeline();
                bindPipeline(cmd, boundPipeline);
            }
            if (!key.getDescriptor().equals(assignedDescriptors)) {
                assignedDescriptors = key.getDescriptor();
                setDescriptors(vp, key);
            }
            prepareDraw(cmd, vp);
            constants.firstInstance.set(instance);
            shader.getPushConstants().set(cmd, constants.cache().getBytes());
            shader.bindDescriptors(cmd, key.getDescriptor());
            draw(cmd, key, bucket.size());
            instance += bucket.size();
        }
    }

    /**
     * Assigns the resources of the descriptor sets of {@code key}, under its
     * {@link RenderKey#getDescriptor() descriptor key}. Called before a draw whenever its
     * descriptor key differs from the previous draw's, so the resources of each set may only
     * depend on what the key's descriptor parts of that set tell apart; the sets drawn here hold
     * the same resources for every draw. Resources the shader's entry points do not use are
     * skipped by {@link DescriptorGlobal#setIfUsed}. Overrides should call this method of their
     * superclass.
     *
     * @param vp viewport being rendered
     * @param key render key of the draw
     */
    protected void setDescriptors(ViewPort vp, K key) {
        shader.getWorldMatrices().setIfUsed(key.getDescriptor(), worldMatrices);
        shader.getInstanceIndices().setIfUsed(key.getDescriptor(), instanceIndices);
        shader.getMaterials().setIfUsed(key.getDescriptor(), materials.getArray());
        shader.getBoneMatrices().setIfUsed(key.getDescriptor(), SkinningControl.getBoneMatrixBuffer(engine));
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
     * Sets the skinning constant for {@code node}.
     */
    @Override
    protected void configureKey(ViewPort vp, int node, K key) {
        super.configureKey(vp, node, key);
        key.specialize(shader.getSkinning(), scene.getProperty(BoneMatrices.class, node, Vector2i.ZERO).y > 0);
    }

    /**
     * Reserves an instance per node of {@code buckets}, in order, and writes each node's world
     * matrix, material slot and first bone.
     *
     * @return index of the first instance reserved
     */
    private int writeInstances(CommandBuffer cmd, List<RenderBucket<K>> buckets) {
        int count = 0;
        for (RenderBucket<K> b : buckets) {
            count += b.size();
        }
        int instance = worldMatrices.reserve(cmd, count);
        if (instanceIndices.reserve(cmd, count) != instance) {
            throw new IllegalStateException("Instance buffers are out of step.");
        }
        // note: multithreading can make this slightly faster but at the cost of far more CPU time spent. The main
        // bottleneck for many instances seems to be memory reading/writing, not the actual work done.
        int firstInstance = instance;
        for (RenderBucket<K> b : buckets) {
            for (int i = 0, n = b.size(); i < n; i++, instance++) {
                int node = b.get(i);
                worldMatrices.get(instance).matrix.set(scene.getWorldMatrix(node, tempWorld));
                InstanceIndices indices = instanceIndices.get(instance);
                indices.material.set(materials.getSlot(node));
                indices.firstBone.set(scene.getProperty(BoneMatrices.class, node, Vector2i.ZERO).x);
            }
        }
        worldMatrices.flush(cmd);
        instanceIndices.flush(cmd);
        return firstInstance;
    }

    private static class WorldMatrix extends Std430Struct {
        final Mat4Field matrix = add(new Mat4Field());
    }

    /**
     * The indices of an instance's material and first bone, read by the shader as an ivec2.
     */
    private static class InstanceIndices extends Std430Struct {
        final IntField material = add(new IntField());
        final IntField firstBone = add(new IntField());
    }

}
