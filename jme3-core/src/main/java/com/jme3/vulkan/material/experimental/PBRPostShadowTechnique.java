package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPort;
import com.jme3.shadow.AbstractShadowRenderer;
import com.jme3.shadow.ShadowPass;
import com.jme3.shadow.ShadowLibrary;
import com.jme3.shadow.ShadowViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;

/**
 * Renders the shadows of a {@link ShadowViewPort} over the nodes tagged {@code "pbr"} and
 * {@value AbstractShadowRenderer#RECEIVE_TAG}, with the {@value ShadowLibrary#POST_SHADOW} entry
 * points of the PBR shader. Nodes are instanced as {@link PBRTechnique} instances them.
 * <p>
 * Each shadow renderer's pass is rendered with descriptor sets of its own, so the technique
 * renders the shadows of at most as many renderers as it was created for.
 */
public class PBRPostShadowTechnique extends PBRTechnique {

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the instance buffers initially have room for
     * @param maxRenderers number of shadow renderers whose shadows are rendered
     */
    public PBRPostShadowTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, int maxRenderers) {
        super(scene, engine, frames, memberCount, ShadowLibrary.POST_SHADOW, maxRenderers);
    }

    /**
     * @throws IllegalArgumentException if {@code vp} is not a {@link ShadowViewPort}
     */
    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {
        ShadowViewPort.passOf(vp).specializeReceivers(shader.getShadows());
        super.render(cmd, vp, nodes);
    }

    @Override
    protected RenderList.Section take(RenderList.Section nodes) {
        return nodes.partition(n -> scene.hasTag(getTag(), n)
                && scene.hasTag(AbstractShadowRenderer.RECEIVE_TAG, n) && scene.hasMesh(n));
    }

    /**
     * @return the shadow pass of {@code vp}, so each renderer has descriptor sets of its own
     */
    @Override
    protected Object getDescriptorKey(ViewPort vp, int node) {
        return ShadowViewPort.passOf(vp);
    }

    @Override
    protected void setDescriptors(ViewPort vp, Object key, int node) {
        super.setDescriptors(vp, key, node);
        ShadowViewPort.passOf(vp).setReceiverDescriptors(shader.getShadows(), key);
    }

    @Override
    protected PipelineKey createPipelineKey(ViewPort vp, int node) {
        PipelineKey key = super.createPipelineKey(vp, node);
        ShadowViewPort.passOf(vp).setupReceiverPipeline(key);
        return key;
    }

    @Override
    protected void prepareDraw(CommandBuffer cmd, ViewPort vp) {
        ShadowPass pass = ShadowViewPort.passOf(vp);
        pass.setReceiverDepthBias(cmd);
        constants.shadowPass.set(pass.getIndex());
    }

}
