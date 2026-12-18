package com.jme3.shadow.technique;

import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPort;
import com.jme3.shadow.AbstractShadowRenderer;
import com.jme3.shadow.ShadowLibrary;
import com.jme3.shadow.ShadowViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.material.experimental.PBRTechnique;
import com.jme3.vulkan.material.experimental.RenderKey;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.shadergen.impl.PBR;

import java.util.List;

/**
 * Renders the nodes tagged {@code "pbr"} and {@value AbstractShadowRenderer#CAST_TAG} into the
 * shadow map of a {@link ShadowViewPort}, with the {@value ShadowLibrary#PRE_SHADOW} entry points
 * of the {@link PBR} shader, which render only depth. Nodes are instanced as {@link PBRTechnique}
 * instances them.
 */
public class PBRPreShadowTechnique extends PBRTechnique {

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the instance buffers initially have room for
     */
    public PBRPreShadowTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        super(scene, engine, frames, memberCount, new PBR(ShadowLibrary.PRE_SHADOW), 1);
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
    public boolean select(int node) {
        return super.select(node) && scene.hasTag(AbstractShadowRenderer.CAST_TAG, node);
    }

    @Override
    protected Object getKeyContext(ViewPort vp) {
        return List.of(super.getKeyContext(vp), ShadowViewPort.passOf(vp).getCasterKeyState());
    }

    @Override
    protected void configureKey(ViewPort vp, int node, RenderKey key) {
        super.configureKey(vp, node, key);
        ShadowViewPort.passOf(vp).setupCasterPipeline(key.getPipeline());
    }

    @Override
    protected void prepareDraw(CommandBuffer cmd, ViewPort vp) {
        ShadowViewPort.passOf(vp).setCasterDepthBias(cmd);
    }

}
