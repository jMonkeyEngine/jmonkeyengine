package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPort;
import com.jme3.shadow.AbstractShadowRenderer;
import com.jme3.shadow.ShadowLibrary;
import com.jme3.shadow.ShadowViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;

/**
 * Renders the nodes tagged {@code "pbr"} and {@value AbstractShadowRenderer#CAST_TAG} into the
 * shadow map of a {@link ShadowViewPort}, with the {@value ShadowLibrary#PRE_SHADOW} entry points
 * of the PBR shader. Nodes are instanced as {@link PBRTechnique} instances them.
 */
public class PBRPreShadowTechnique extends PBRTechnique {

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the instance buffers initially have room for
     */
    public PBRPreShadowTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        super(scene, engine, frames, memberCount, ShadowLibrary.PRE_SHADOW, 1);
    }

    /**
     * @throws IllegalArgumentException if {@code vp} is not a {@link ShadowViewPort}
     */
    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {
        ShadowViewPort.passOf(vp);
        super.render(cmd, vp, nodes);
    }

    @Override
    protected RenderList.Section take(RenderList.Section nodes) {
        return nodes.partition(n -> scene.hasTag(getTag(), n)
                && scene.hasTag(AbstractShadowRenderer.CAST_TAG, n) && scene.hasMesh(n));
    }

    @Override
    protected PipelineKey createPipelineKey(ViewPort vp, int node) {
        PipelineKey key = super.createPipelineKey(vp, node);
        ShadowViewPort.passOf(vp).setupCasterPipeline(key);
        return key;
    }

    @Override
    protected void prepareDraw(CommandBuffer cmd, ViewPort vp) {
        ShadowViewPort.passOf(vp).setCasterDepthBias(cmd);
    }

}
