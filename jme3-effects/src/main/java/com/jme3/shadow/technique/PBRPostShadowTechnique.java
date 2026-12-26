package com.jme3.shadow.technique;

import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPort;
import com.jme3.shadow.AbstractShadowRenderer;
import com.jme3.shadow.PBRShadows;
import com.jme3.shadow.ShadowDrawConstants;
import com.jme3.shadow.ShadowLibrary;
import com.jme3.shadow.ShadowPass;
import com.jme3.shadow.ShadowViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.material.experimental.PBRTechnique;
import com.jme3.vulkan.material.experimental.RenderKey;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;

import java.util.List;

/**
 * Renders the shadows of a {@link ShadowViewPort} over the nodes tagged {@code "pbr"} and
 * {@value AbstractShadowRenderer#RECEIVE_TAG}, with the {@value ShadowLibrary#POST_SHADOW} entry
 * points of the {@link PBRShadows} shader. Nodes are instanced as {@link PBRTechnique} instances
 * them.
 * <p>
 * Each shadow renderer's pass is rendered with a descriptor set {@value ShadowLibrary#SHADOW_SET}
 * of its own, so the technique renders the shadows of at most as many renderers as it was created
 * for; the passes share the other descriptor sets, such as the textures'.
 */
public class PBRPostShadowTechnique extends PBRTechnique {

    private final PBRShadows shadowShader;

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the instance buffers initially have room for
     * @param maxRenderers number of shadow renderers whose shadows are rendered
     */
    public PBRPostShadowTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, int maxRenderers) {
        this(scene, engine, frames, memberCount, maxRenderers, new PBRShadows(ShadowLibrary.POST_SHADOW));
    }

    private PBRPostShadowTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, int maxRenderers,
                                   PBRShadows shader) {
        // each set needs a key per texture set or per pass, whichever it is keyed by
        super(scene, engine, frames, memberCount, shader, Math.max(memberCount, maxRenderers));
        this.shadowShader = shader;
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
        return super.select(node) && scene.hasTag(AbstractShadowRenderer.RECEIVE_TAG, node);
    }

    @Override
    protected Object getKeyContext(ViewPort vp) {
        return List.of(super.getKeyContext(vp), ShadowViewPort.passOf(vp).getReceiverKeyState());
    }

    @Override
    protected RenderKey createRenderKey(ViewPort vp, int node) {
        return super.createRenderKey(vp, node).addDescriptor(ShadowLibrary.SHADOW_SET, ShadowViewPort.passOf(vp));
    }

    @Override
    protected void setDescriptors(ViewPort vp, RenderKey key) {
        super.setDescriptors(vp, key);
        ShadowViewPort.passOf(vp).setReceiverDescriptors(shadowShader.getShadows(), key.getDescriptor());
    }

    @Override
    protected void configureKey(ViewPort vp, int node, RenderKey key) {
        super.configureKey(vp, node, key);
        ShadowPass pass = ShadowViewPort.passOf(vp);
        pass.specializeReceivers(shadowShader.getShadows(), key);
        pass.setupReceiverPipeline(key.getPipeline());
    }

    @Override
    protected void prepareDraw(CommandBuffer cmd, ViewPort vp) {
        ShadowPass pass = ShadowViewPort.passOf(vp);
        pass.setReceiverDepthBias(cmd);
        // the shader's push constants are ShadowDrawConstants, which the constants are created as
        ((ShadowDrawConstants) constants).shadowPass.set(pass.getIndex());
    }

}
