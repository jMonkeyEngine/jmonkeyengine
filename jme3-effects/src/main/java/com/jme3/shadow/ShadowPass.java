package com.jme3.shadow;

import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.descriptors.DescriptorSetKeys;
import com.jme3.vulkan.material.experimental.PipelineKey;
import com.jme3.vulkan.pipeline.CompareOp;
import com.jme3.vulkan.pipeline.graphics.ColorBlendAttachment;
import com.jme3.vulkan.pipeline.graphics.DepthTest;
import com.jme3.vulkan.shadergen.Shader;
import com.jme3.vulkan.shadergen.Specialization;
import com.jme3.vulkan.shadergen.SpecializationTarget;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

/**
 * What the techniques rendering an {@link AbstractShadowRenderer}'s {@link ShadowViewPort
 * viewports} need to render its shadows: how casters are rendered into its shadow maps, and the
 * shadow maps and other data receivers are rendered with. Techniques render casters with their
 * shader's {@value ShadowLibrary#PRE_SHADOW} entry points, and receivers with its
 * {@value ShadowLibrary#POST_SHADOW} entry points, which compute shadows with a
 * {@link ShadowLibrary}. A shadow filter renders its pass with a {@link ShadowLibrary} too.
 */
public final class ShadowPass {

    /**
     * Depth bias of receivers, pulling them toward the camera so they pass the depth test against
     * the scene they were already rendered to.
     */
    private static final float RECEIVER_SLOPE_BIAS = -0.1f;

    private final AbstractShadowRenderer renderer;
    // the descriptor keys each library was given this pass's resources for, released on cleanup
    private final Map<ShadowLibrary, Set<Object>> descriptorKeys = new IdentityHashMap<>();
    private int index;

    ShadowPass(AbstractShadowRenderer renderer) {
        this.renderer = renderer;
    }

    /**
     * Gets the index of this pass's data in the {@link ShadowLibrary#getShadowPasses() pass buffer}
     * this frame, which receivers are to give the {@link ShadowLibrary} methods computing their
     * shadows, usually as a push constant.
     *
     * @return pass index
     */
    public int getIndex() {
        return index;
    }

    void setIndex(int index) {
        this.index = index;
    }

    /**
     * Sets up the pipeline of a caster: it is drawn with the renderer's
     * {@link AbstractShadowRenderer#setPreShadowCullMode cull mode}, writing depth with a depth
     * bias, which {@link #setCasterDepthBias} sets.
     *
     * @param key pipeline key made from the caster's render state
     */
    public void setupCasterPipeline(PipelineKey key) {
        key.setCullMode(renderer.preShadowCullMode);
        key.setDepthTest(new DepthTest(true, true, CompareOp.LessOrEqual, true));
        key.setBlend(new ColorBlendAttachment(false));
    }

    /**
     * Gets the renderer's settings that {@link #setupCasterPipeline} applies, to tell apart the
     * cached render keys of casters (see
     * {@link com.jme3.vulkan.material.experimental.AbstractShadingTechnique#getKeyContext}).
     *
     * @return comparable caster settings
     */
    public Object getCasterKeyState() {
        return Arrays.asList(renderer.preShadowCullMode);
    }

    /**
     * Gets the renderer's settings that {@link #specializeReceivers} applies, to tell apart the
     * cached render keys of receivers (see
     * {@link com.jme3.vulkan.material.experimental.AbstractShadingTechnique#getKeyContext}).
     *
     * @return comparable receiver settings
     */
    public Object getReceiverKeyState() {
        return Arrays.asList(renderer.lightType, renderer.renderBackFacesShadows, renderer.fadeInfo != null,
                renderer.shadowCompareMode, renderer.edgeFilteringMode);
    }

    /**
     * Sets the depth bias of casters, after a caster pipeline is bound.
     *
     * @param cmd command buffer being recorded
     */
    public void setCasterDepthBias(CommandBuffer cmd) {
        cmd.cmdSetDepthBias(renderer.preShadowConstantBias, 0f, renderer.preShadowSlopeBias);
    }

    /**
     * Sets up the pipeline of a receiver: it is drawn over the scene, testing against the scene's
     * depth with a depth bias, which {@link #setReceiverDepthBias} sets, without writing to it,
     * and its output is multiplied into the scene's color.
     *
     * @param key pipeline key made from the receiver's render state
     */
    public void setupReceiverPipeline(PipelineKey key) {
        key.setDepthTest(new DepthTest(true, false, CompareOp.LessOrEqual, true));
        key.setBlend(new ColorBlendAttachment(ColorBlendAttachment.Mode.Modulate));
    }

    /**
     * Sets the depth bias of receivers, after a receiver pipeline is bound.
     *
     * @param cmd command buffer being recorded
     */
    public void setReceiverDepthBias(CommandBuffer cmd) {
        cmd.cmdSetDepthBias(0f, 0f, RECEIVER_SLOPE_BIAS);
    }

    /**
     * Specializes the shadow constants of {@code shader} for this pass's receivers, in the
     * shader itself. Must be called before the receivers' pipeline keys are made.
     *
     * @param shader shadow library of the shader rendering the receivers, which is compiled
     */
    public void specializeReceivers(ShadowLibrary shader) {
        Shader host = shader.getHost();
        if (host != null) {
            specializeReceivers(shader, host);
        }
    }

    /**
     * Gives the shadow constants of {@code shader} the values for this pass's receivers, in
     * {@code target}, such as a receiver's render key.
     *
     * @param shader shadow library of the shader rendering the receivers, which is compiled
     * @param target takes the constants' values
     */
    public void specializeReceivers(ShadowLibrary shader, SpecializationTarget target) {
        setIfUsed(shader, target, shader.LIGHT_TYPE, renderer.lightType.getId());
        setIfUsed(shader, target, shader.BACKFACE_SHADOWS, renderer.renderBackFacesShadows);
        setIfUsed(shader, target, shader.FADE, renderer.fadeInfo != null);
        setIfUsed(shader, target, shader.HARDWARE_SHADOWS, renderer.shadowCompareMode == CompareMode.Hardware);
        setIfUsed(shader, target, shader.FILTER_MODE, renderer.edgeFilteringMode.getMaterialParamValue());
    }

    /**
     * Assigns the shadow maps and the pass data to the shadow globals of {@code shader} for
     * {@code key}. The renderer releases {@code key}'s descriptors from the shader using
     * {@code shader} when it is cleaned up; only those of set {@value ShadowLibrary#SHADOW_SET} if
     * {@code key} is a {@link DescriptorSetKeys}, since its other sets may be shared with other
     * passes.
     *
     * @param shader shadow library of the shader rendering the receivers, which is compiled
     * @param key descriptor key the receivers are rendered with, whose key for set
     *            {@value ShadowLibrary#SHADOW_SET} must tell this pass apart from others
     */
    public void setReceiverDescriptors(ShadowLibrary shader, Object key) {
        AbstractShadowRenderer.ShadowMap[] maps = renderer.getShadowMaps();
        descriptorKeys.computeIfAbsent(shader, s -> new HashSet<>()).add(DescriptorSetKeys.resolve(key, ShadowLibrary.SHADOW_SET));
        shader.getShadowPasses().setIfUsed(key, renderer.getPassData());
        boolean linear = renderer.edgeFilteringMode == EdgeFilteringMode.Bilinear;
        for (int i = 0; i < maps.length; i++) {
            shader.getHardwareShadowMap(i).setIfUsed(key, linear ? maps[i].compareLinearTexture : maps[i].compareNearestTexture);
            shader.getDepthMap(i).setIfUsed(key, maps[i].depthTexture);
        }
    }

    /**
     * Releases the descriptors given this pass's resources.
     */
    void release() {
        for (Map.Entry<ShadowLibrary, Set<Object>> e : descriptorKeys.entrySet()) {
            Shader host = e.getKey().getHost();
            for (Object key : e.getValue()) {
                host.releaseDescriptors(key);
            }
        }
        descriptorKeys.clear();
    }

    private static void setIfUsed(ShadowLibrary shader, SpecializationTarget target, Specialization<?> g, Object value) {
        Shader host = shader.getHost();
        if (host != null && host.getUsedGlobals().get(g.getKey()) == g) {
            target.specialize(g, value);
        }
    }

}
