/*
 * Copyright (c) 2009-2026 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.environment.baker;

import com.jme3.backend.Engine;
import com.jme3.texture.Texture;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.material.experimental.PipelineKey;
import com.jme3.vulkan.material.shader.ShaderModule;
import com.jme3.vulkan.pipeline.CompareOp;
import com.jme3.vulkan.pipeline.CullMode;
import com.jme3.vulkan.pipeline.Pipeline;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.LoadStorePolicy;
import com.jme3.vulkan.pipeline.graphics.DepthTest;

import java.awt.Point;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws one {@link IBLKernels kernel} over whole targets. The kernel's shader is compiled when
 * the pass is created, and a pipeline is created for each set of target formats it renders to.
 * <p>
 * The pass is the key of its shader's descriptor sets, so the textures it samples must stay the
 * same while it renders in one frame.
 */
final class BakePass {

    // every texel of the target is written, so nothing is loaded
    private static final LoadStorePolicy LOAD_STORE = new LoadStorePolicy(
            EngineImage.Load.DontCare, EngineImage.Load.DontCare, EngineImage.Store.Store, EngineImage.Store.DontCare);

    private final IBLKernels shader;
    private final IBLKernels.Constants constants = MemoryAllocator.malloc(new IBLKernels.Constants());
    private final Collection<ShaderModule> stages;
    private final PipelineLayout layout;
    private final Map<PipelineKey, Pipeline> pipelines = new HashMap<>();

    /**
     * @param engine engine to create the shader's resources with
     * @param frames cycle of frames in flight the pass renders in
     * @param kernel tag of the kernel to draw
     */
    BakePass(Engine engine, FrameCycle frames, String kernel) {
        shader = new IBLKernels(kernel);
        shader.compile(engine, frames, 1);
        stages = shader.getModules().values();
        layout = engine.createPipelineLayout(shader.getSetLayouts(), shader.getPushConstantRanges());
    }

    /**
     * @return the values pushed before each draw, which may be changed between draws
     */
    IBLKernels.Constants getConstants() {
        return constants;
    }

    /**
     * Sets the environment map the kernel samples, if it samples one.
     */
    void setEnvMap(Texture envMap) {
        shader.getEnvMap().setIfUsed(this, envMap);
    }

    /**
     * Sets the texture the kernel copies, if it copies one.
     */
    void setSource(Texture source) {
        shader.getSource().setIfUsed(this, source);
    }

    /**
     * Records drawing the kernel over the whole of {@code target}, whose rendering is begun and
     * ended here.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     * @param target frame buffer to draw over
     */
    void render(CommandBuffer cmd, FrameBuffer target) {
        target.begin(cmd, LOAD_STORE);
        cmd.cmdBindPipeline(getPipeline(target));
        // not flipped, so texture coordinates start at the target's first texel
        Point size = target.getArea();
        cmd.cmdSetViewport(0, 0, size.x, size.y, 0, 1);
        cmd.cmdSetScissor(0, 0, size.x, size.y);
        if (!layout.getPushConstantRanges().isEmpty()) {
            shader.getPushConstants().set(cmd, constants.cache().getBytes());
        }
        shader.bindDescriptors(cmd, this);
        cmd.cmdDraw(3, 1);
        target.end(cmd);
    }

    private Pipeline getPipeline(FrameBuffer target) {
        PipelineKey key = new PipelineKey();
        key.setCullMode(CullMode.None);
        key.setDepthTest(new DepthTest(false, false, CompareOp.Always, false));
        key.setPushConstants(layout.getPushConstantRanges());
        key.setSpecialization(shader.getSpecializationConstants());
        key.setAttachments(target);
        return pipelines.computeIfAbsent(key, k -> layout.createGraphicsPipeline(stages, k));
    }

    /**
     * Releases the descriptor sets of this pass. The compiled shader and pipelines are kept until
     * the device is destroyed.
     */
    void release() {
        shader.releaseDescriptors(this);
    }

}
