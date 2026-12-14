package com.jme3.vulkan.material.experimental;

import com.jme3.anim.SkinningControl;
import com.jme3.backend.Engine;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector2i;
import com.jme3.renderer.ViewPort;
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
import com.jme3.vulkan.scene.properties.*;
import com.jme3.vulkan.shadergen.DescriptorGlobal;
import com.jme3.vulkan.shadergen.impl.PBR;

/**
 * Renders nodes tagged {@code "pbr"} with simple PBR materials made from the node's
 * {@link BaseColor}, {@link Metallic} and {@link Roughness}.
 * <p>
 * Nodes are instanced automatically: each run of consecutive nodes, in the order the bucket sorted
 * them, that render the same mesh with the same pipeline is drawn with one instanced draw call.
 * Each node's world matrix, material and first bone are written to storage buffers the shader
 * reads by instance, so instances keep their own transform, material and skeleton, and are still
 * culled and sorted individually. Nodes only need to share a mesh to be instanced, e.g. by
 * {@link Scene#setMeshInheritMode pushing} it from a common parent.
 * <p>
 * Nodes draw the LOD of their mesh's index buffer selected, per viewport, bindToHostMemoryby their
 * {@link LodSelectorType LOD selector}, or else by their mesh's
 * {@link com.jme3.scene.Mesh#getLodSelector() default selector}; nodes with neither draw LOD 0. Nodes sharing a mesh but at different LODs are drawn
 * in separate runs, so LODs split instancing only where they differ.
 */
public class PBRTechnique extends AbstractShadingTechnique<PBR> {

    public static final String TAG = "pbr";

    /**
     * Every draw binds the same descriptors, since everything that differs between nodes is read
     * from the storage buffers by instance.
     */
    private static final Object DESCRIPTOR_KEY = new Object();

    protected final PBR.DrawConstants constants = MemoryAllocator.malloc(new PBR.DrawConstants());
    private final MaterialPipe materials;
    private final InstanceBuffer<WorldMatrix> worldMatrices;
    private final InstanceBuffer<InstanceIndices> instanceIndices;
    private final Matrix4f tempWorld = new Matrix4f();

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room for
     */
    public PBRTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        this(scene, engine, frames, memberCount, "default", 1);
    }

    /**
     * Creates a technique rendering nodes tagged {@code "pbr"} with other entry points of the
     * {@link PBR} shader, e.g. to render shadows.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room for
     * @param shaderTag tag of the shader's entry points to render with
     * @param descriptorKeyCount number of {@link #getDescriptorKey descriptor keys} to allocate
     *                           descriptor sets for
     */
    protected PBRTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, String shaderTag, int descriptorKeyCount) {
        super(scene, engine, frames, new PBR(shaderTag), TAG, descriptorKeyCount);
        materials = scene.getComponent(MaterialPipe.class, s -> {
            StructList<Material> list = new StructList<>(new Material(), memberCount,
                    bytes -> engine.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Storage));
            list.setupLayout(StructLayout.std430);
            return new MaterialPipe(s, list);
        });
        worldMatrices = new InstanceBuffer<>(engine, frames, new WorldMatrix(), memberCount);
        instanceIndices = new InstanceBuffer<>(engine, frames, new InstanceIndices(), memberCount);
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {

        RenderList.Section sect = take(nodes);
        if (sect.isEmpty()) {
            return;
        }

        // every instance is written before any draw, since a material slot acquired here may grow
        // the material buffer, which replaces it
        int firstInstance = writeInstances(sect, (node, instance) -> {
            worldMatrices.get(instance).matrix.set(scene.getWorldMatrix(node, tempWorld));
            InstanceIndices indices = instanceIndices.get(instance);
            indices.material.set(materials.getSlot(node));
            indices.firstBone.set(scene.getProperty(BoneMatrices.class, node, Vector2i.ZERO).x);
        }, worldMatrices, instanceIndices);
        materials.getArray().getBuffer().flushCache();

        Object key = getDescriptorKey(vp);
        setDescriptors(vp, key);

        constants.viewProjection.set(vp.getCamera().getViewProjectionMatrix());

        drawInstanced(cmd, vp, sect, firstInstance, instance -> {
            prepareDraw(cmd, vp);
            constants.firstInstance.set(instance);
            shader.getConstants().set(cmd, constants.cache().getBytes());
            shader.bindDescriptors(cmd, key);
        });

    }

    /**
     * Gets the key of the descriptor sets {@code vp} is rendered with.
     *
     * @param vp viewport being rendered
     * @return descriptor key; the same one for every viewport unless overridden
     */
    protected Object getDescriptorKey(ViewPort vp) {
        return DESCRIPTOR_KEY;
    }

    /**
     * Assigns the resources of the descriptor sets {@code vp} is rendered with. Resources the
     * shader's entry points do not use are skipped.
     *
     * @param vp viewport being rendered
     * @param key {@link #getDescriptorKey descriptor key} of {@code vp}
     */
    protected void setDescriptors(ViewPort vp, Object key) {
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
        return super.createPipelineKey(vp, node);
    }

    /**
     * A node's material. In std430 it is two vec4, which is how the shader reads it.
     */
    public static class Material extends Struct {
        public final Field<ColorRGBA> baseColor = add(new Field<>(new ColorRGBA()));
        public final Field<Float> metallic = add(new Field<>(0f));
        public final Field<Float> roughness = add(new Field<>(0f));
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

    public static class MaterialPipe extends StructPipe<Material> {

        private MaterialPipe(Scene scene, StructList<Material> array) {
            super(scene, array);
            map(BaseColor.class, m -> m.baseColor);
            map(Metallic.class, m -> m.metallic);
            map(Roughness.class, m -> m.roughness);
        }

    }

}
