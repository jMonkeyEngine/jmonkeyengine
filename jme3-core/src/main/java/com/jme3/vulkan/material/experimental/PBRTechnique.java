package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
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
public class PBRTechnique extends InstancedTechnique<PBR, RenderKey<Object>> {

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
     * @param descriptorKeyCount number of different {@link #getDescriptor descriptors} to allocate
     *                           descriptor sets for
     */
    protected PBRTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, String shaderTag, int descriptorKeyCount) {
        super(scene, engine, frames, new PBR(shaderTag), TAG, memberCount, descriptorKeyCount,
                materialPipe(scene, engine, memberCount, MaterialPipe.class, new PBR.Material(), MaterialPipe::new));
    }

    @Override
    protected RenderKey<Object> createRenderKey(ViewPort vp, int node) {
        Mesh mesh = scene.getMesh(node);
        PipelineKey pipeline = PipelineKey.create(scene.getNode(node), shader, layout, vp.getOutputFrameBuffer());
        return new RenderKey<>(shader, pipeline, getDescriptor(vp, node), mesh, selectLod(node, mesh));
    }

    /**
     * Gets the {@link RenderKey#getDescriptor() descriptor} {@code node} is drawn with, which keys
     * the descriptor sets drawn with.
     *
     * @param vp viewport rendering the node
     * @param node node id
     * @return null unless overridden, since materials need no resources of their own
     */
    protected Object getDescriptor(ViewPort vp, int node) {
        return null;
    }

    /**
     * Writes each node's {@link PBR.Material} from its properties.
     */
    public static class MaterialPipe extends StructPipe<PBR.Material> {

        private MaterialPipe(Scene scene, StructList<PBR.Material> array) {
            super(scene, array);
            map(BaseColor.class, m -> m.baseColor);
            map(Metallic.class, m -> m.metallic);
            map(Roughness.class, m -> m.roughness);
        }

    }

}
