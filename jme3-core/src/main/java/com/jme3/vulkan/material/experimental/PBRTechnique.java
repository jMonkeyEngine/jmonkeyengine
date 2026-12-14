package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.math.ColorRGBA;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.*;
import com.jme3.vulkan.shadergen.impl.PBR;

/**
 * Renders nodes tagged {@code "pbr"} with simple PBR materials made from the node's
 * {@link BaseColor}, {@link Metallic} and {@link Roughness}. Nodes are drawn instanced, as
 * {@link InstancedTechnique} describes.
 */
public class PBRTechnique extends InstancedTechnique<PBR> {

    public static final String TAG = "pbr";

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
        super(scene, engine, frames, new PBR(shaderTag), TAG, memberCount, descriptorKeyCount,
                materialPipe(scene, engine, memberCount, MaterialPipe.class, new Material(), MaterialPipe::new));
    }

    /**
     * A node's material. In std430 it is {@value PBR#MATERIAL_VECTORS} vec4, which is how the
     * shader reads it.
     */
    public static class Material extends Struct {
        public final Field<ColorRGBA> baseColor = add(new Field<>(new ColorRGBA()));
        public final Field<Float> metallic = add(new Field<>(0f));
        public final Field<Float> roughness = add(new Field<>(0f));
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
