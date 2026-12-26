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
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.texture.image.ImageRaster;
import com.jme3.texture.image.ImageStaging;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.util.Flag;

import java.util.logging.Logger;

/**
 * An env baker for IBL that bakes the specular map and the spherical harmonics coefficients of
 * the irradiance on the GPU. This is lighter on VRAM, but it is not as parallelized as
 * {@link IBLGLEnvBaker}. Only the 9 coefficients are read back to the host.
 *
 * @author Riccardo Balbo
 */
public class IBLGLEnvBakerLight extends IBLHybridEnvBakerLight {

    private static final Logger LOG = Logger.getLogger(IBLGLEnvBakerLight.class.getName());
    private static final int DEFAULT_FAST_SH_SAMPLE_COUNT = 8192;
    // scale of the coefficients written to normalized targets, which cannot hold them otherwise
    private static final float REMAP_MAX_VALUE = 0.05f;

    /**
     * Selects how spherical harmonics coefficients are baked on the GPU.
     */
    public enum SphericalHarmonicsMode {
        /**
         * Use Hammersley sampling.
         */
        FAST,
        /**
         * Integrate every cubemap texel in a single shader pass.
         */
        QUALITY
    }

    private SphericalHarmonicsMode sphericalHarmonicsMode = SphericalHarmonicsMode.FAST;
    private int sphericalHarmonicsFastPathSampleCount = DEFAULT_FAST_SH_SAMPLE_COUNT;
    private EngineImage shImage;
    private FrameBuffer shFrameBuffer;
    private ImageStaging shStaging;
    private BakePass shPass;
    private float remapMaxValue;

    /**
     * Create a new IBL env baker.
     *
     * @param engine engine to render with and create resources with
     * @param frames cycle of frames in flight the baker renders in
     * @param format format of the cube maps, or null for the best the device supports
     * @param depthFormat format of the depth buffer the environment is rendered with, or null for
     *                    the best the device supports
     * @param envSize size in pixels of the output environment cube map (e.g. 1024)
     * @param specularSize size in pixels of the output specular cube map (e.g. 1024)
     */
    public IBLGLEnvBakerLight(Engine engine, FrameCycle frames, Format format, Format depthFormat,
                              int envSize, int specularSize) {
        super(engine, frames, format, depthFormat, envSize, specularSize);
    }

    /**
     * Sets how spherical harmonics coefficients are baked.
     *
     * @param mode the spherical harmonics bake mode
     */
    public void setSphericalHarmonicsMode(SphericalHarmonicsMode mode) {
        if (mode == null) {
            throw new IllegalArgumentException("mode cannot be null");
        }
        this.sphericalHarmonicsMode = mode;
    }

    /**
     * Returns the current spherical harmonics bake mode.
     *
     * @return the spherical harmonics bake mode
     */
    public SphericalHarmonicsMode getSphericalHarmonicsMode() {
        return sphericalHarmonicsMode;
    }

    /**
     * Sets the sample count used by the Hammersley spherical harmonics fast path.
     *
     * @param sampleCount the number of samples, must be positive
     */
    public void setSphericalHarmonicsFastPathSampleCount(int sampleCount) {
        if (sampleCount <= 0) {
            throw new IllegalArgumentException("sampleCount must be greater than zero");
        }
        this.sphericalHarmonicsFastPathSampleCount = sampleCount;
    }

    /**
     * Returns the sample count used by the Hammersley spherical harmonics fast path.
     *
     * @return the Hammersley sample count
     */
    public int getSphericalHarmonicsFastPathSampleCount() {
        return sphericalHarmonicsFastPathSampleCount;
    }

    /**
     * Records computing the coefficients into a 9 by 1 target, and reading it back to the host.
     */
    @Override
    public void bakeSphericalHarmonicsCoefficients(CommandBuffer cmd) {
        checkEnvironmentBaked();
        if (shPass == null) {
            createShTarget();
            shPass = new BakePass(engine, frames, IBLKernels.SPHERICAL_HARMONICS);
            shPass.setEnvMap(getEnvMap());
        }
        IBLKernels.Constants c = shPass.getConstants();
        c.fastSphericalHarmonics.set(sphericalHarmonicsMode == SphericalHarmonicsMode.FAST ? 1 : 0);
        c.sampleCount.set(sphericalHarmonicsFastPathSampleCount);
        c.remapMaxValue.set(remapMaxValue);
        shPass.render(cmd, shFrameBuffer);
        shStaging.recordDownload(cmd);
        shPending = true;
    }

    private void createShTarget() {
        Format format = engine.findSupportedFormat(EngineImage.Tiling.Optimal, Flag.of(FormatFeature.ColorAttachment),
                Format.RGBA32_SFloat, Format.RGBA16_SFloat).orElse(null);
        if (format == null) {
            LOG.warning("Float render targets not supported, using RGBA8 instead. This may cause accuracy issues.");
            format = Format.RGBA8_UNorm;
            remapMaxValue = REMAP_MAX_VALUE;
        }
        shImage = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setFormat(format)
                .setSize(SphericalHarmonics.COEFFICIENT_COUNT, 1, 1)
                .setRoles(Flag.of(EngineImage.Role.ColorAttachment, EngineImage.Role.TransferSrc)));
        shFrameBuffer = new FrameBuffer();
        shFrameBuffer.addColorTarget(RenderTarget.createColorTarget(engine.createImageView(shImage)));
        shStaging = new ImageStaging(engine, shImage, 0, 1);
    }

    @Override
    protected Vector3f[] readSphericalHarmonics() {
        shStaging.completeDownload();
        ImageRaster raster = shStaging.getRaster(0, 0, false);
        Vector3f[] coefficients = new Vector3f[SphericalHarmonics.COEFFICIENT_COUNT];
        ColorRGBA c = new ColorRGBA();
        float weightSum = 0f;
        for (int i = 0; i < coefficients.length; i++) {
            raster.getPixel(i, 0, c);
            coefficients[i] = new Vector3f(c.r, c.g, c.b);
            if (weightSum == 0f) {
                weightSum = c.a;
            } else if (weightSum != c.a) {
                LOG.warning("SH weight is not uniform, this may cause issues.");
            }
        }
        if (remapMaxValue > 0f) {
            weightSum /= remapMaxValue;
        }
        for (Vector3f coefficient : coefficients) {
            if (remapMaxValue > 0f) {
                coefficient.divideLocal(remapMaxValue);
            }
            coefficient.multLocal(4f * FastMath.PI / weightSum);
            assert Vector3f.isValidVector(coefficient);
        }
        return coefficients;
    }

    @Override
    public void clean() {
        if (shPass != null) {
            shPass.release();
            shPass = null;
            shStaging.destroy();
            shImage.destroy();
        }
        super.clean();
    }

}
