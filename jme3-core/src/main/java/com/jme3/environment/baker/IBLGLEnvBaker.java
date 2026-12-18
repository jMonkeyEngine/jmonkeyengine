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
import com.jme3.texture.ImageTexture;
import com.jme3.texture.Texture;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.util.Flag;

/**
 * Fully accelerated env baker for IBL that runs entirely on the GPU.
 *
 * @author Riccardo Balbo
 */
public class IBLGLEnvBaker extends GenericEnvBaker implements IBLEnvBaker {

    private final CubeTarget specular;
    private final CubeTarget irradiance;
    private final ImageTexture brdf;
    private final FrameBuffer brdfFrameBuffer = new FrameBuffer();
    private BakePass irradiancePass, brdfPass;

    /**
     * Create a new IBL env baker.
     *
     * @param engine engine to render with and create resources with
     * @param frames cycle of frames in flight the baker renders in
     * @param format format of the cube maps and the BRDF table, or null for the best the device
     *               supports
     * @param depthFormat format of the depth buffer the environment is rendered with, or null for
     *                    the best the device supports
     * @param envSize size in pixels of the output environment cube map (e.g. 1024)
     * @param specularSize size in pixels of the output specular cube map (e.g. 1024)
     * @param irradianceSize size in pixels of the output irradiance cube map (e.g. 512)
     * @param brdfSize size in pixels of the output BRDF table (e.g. 512)
     */
    public IBLGLEnvBaker(Engine engine, FrameCycle frames, Format format, Format depthFormat,
                         int envSize, int specularSize, int irradianceSize, int brdfSize) {
        super(engine, frames, format, depthFormat, envSize);
        specular = new CubeTarget(engine, colorFormat, specularSize, getSpecularMipLevels(specularSize), Flag.empty(),
                linearSampler);
        irradiance = new CubeTarget(engine, colorFormat, irradianceSize, 1, Flag.empty(), linearSampler);
        brdf = createColorTarget(colorFormat, brdfSize, brdfSize, linearSampler);
        brdfFrameBuffer.addColorTarget(RenderTarget.createColorTarget(brdf.getView()));
    }

    @Override
    public Texture getSpecularIBL() {
        return specular.getTexture();
    }

    @Override
    public Texture getIrradiance() {
        return irradiance.getTexture();
    }

    @Override
    public void bakeSpecularIBL(CommandBuffer cmd) {
        bakeSpecular(cmd, specular);
    }

    @Override
    public ImageTexture genBRTF(CommandBuffer cmd) {
        if (brdfPass == null) {
            brdfPass = new BakePass(engine, frames, IBLKernels.BRDF);
        }
        brdfPass.render(cmd, brdfFrameBuffer);
        brdf.getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
        return brdf;
    }

    @Override
    public void bakeIrradiance(CommandBuffer cmd) {
        checkEnvironmentBaked();
        if (irradiancePass == null) {
            irradiancePass = new BakePass(engine, frames, IBLKernels.IRRADIANCE);
            irradiancePass.setEnvMap(getEnvMap());
        }
        renderCube(cmd, irradiancePass, irradiance, 0);
        irradiance.getTexture().getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
    }

    @Override
    public void clean() {
        if (irradiancePass != null) {
            irradiancePass.release();
            irradiancePass = null;
        }
        if (brdfPass != null) {
            brdfPass.release();
            brdfPass = null;
        }
        specular.destroy();
        irradiance.destroy();
        brdf.destroy();
        super.clean();
    }

}
