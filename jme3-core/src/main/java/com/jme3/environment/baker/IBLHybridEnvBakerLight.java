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
import com.jme3.backend.FrameCycle;
import com.jme3.commands.CommandBuffer;
import com.jme3.formats.Format;
import com.jme3.image.Texture;
import com.jme3.image.raster.ImageRaster;
import com.jme3.image.raster.ImageStaging;
import com.jme3.math.Vector3f;
import com.jme3.util.Flag;

/**
 * An env baker for IBL that bakes the specular map on the GPU and uses spherical harmonics
 * computed on the CPU for the irradiance. This is lighter on VRAM, but reads the environment map
 * back to the host, and takes the CPU's time to compute the coefficients.
 *
 * @author Riccardo Balbo
 */
public class IBLHybridEnvBakerLight extends GenericEnvBaker implements IBLEnvBakerLight {

    private CubeTarget specular;
    private ImageStaging envStaging;
    /**
     * True if spherical harmonics were baked but not yet read back.
     */
    protected boolean shPending = false;
    /** Spherical harmonics coefficients read back from the device. */
    protected Vector3f[] shCoef;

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
    public IBLHybridEnvBakerLight(Engine engine, FrameCycle frames, Format format, Format depthFormat,
                                  int envSize, int specularSize) {
        super(engine, frames, format, depthFormat, envSize);
        specular = new CubeTarget(engine, colorFormat, specularSize, getSpecularMipLevels(specularSize), Flag.empty(),
                linearSampler);
    }

    @Override
    public void bakeSpecularIBL(CommandBuffer cmd) {
        if (specular == null) {
            throw new IllegalStateException("The specular map was detached.");
        }
        bakeSpecular(cmd, specular);
    }

    /**
     * @return the specular map, or null if it was {@link #detachSpecularIBL() detached}
     */
    @Override
    public Texture getSpecularIBL() {
        return specular != null ? specular.getTexture() : null;
    }

    /**
     * Hands the specular map over to the caller, who becomes responsible for destroying it, so it
     * outlives this baker. The specular map can no longer be baked afterward.
     *
     * @return the specular map
     * @throws IllegalStateException if it was already detached
     */
    public Texture detachSpecularIBL() {
        if (specular == null) {
            throw new IllegalStateException("The specular map was already detached.");
        }
        Texture texture = specular.getTexture();
        specular = null;
        return texture;
    }

    /**
     * Records reading the environment map back to the host, whose spherical harmonics are
     * computed when they are first {@link #getSphericalHarmonicsCoefficients() gotten}.
     */
    @Override
    public void bakeSphericalHarmonicsCoefficients(CommandBuffer cmd) {
        checkEnvironmentBaked();
        if (envStaging == null) {
            envStaging = new ImageStaging(engine, getEnvMap().getImage(), 0, 1);
        }
        envStaging.recordDownload(cmd);
        shPending = true;
    }

    @Override
    public Vector3f[] getSphericalHarmonicsCoefficients() {
        if (shPending) {
            shCoef = readSphericalHarmonics();
            SphericalHarmonics.prepare(shCoef);
            shPending = false;
        }
        return shCoef;
    }

    /**
     * Computes the spherical harmonics coefficients baked last, once the command buffer they
     * were baked in has finished executing.
     *
     * @return the coefficients, not yet {@link SphericalHarmonics#prepare prepared}
     */
    protected Vector3f[] readSphericalHarmonics() {
        envStaging.completeDownload();
        ImageRaster[] faces = new ImageRaster[6];
        for (int face = 0; face < 6; face++) {
            faces[face] = envStaging.getRaster(0, face, false);
        }
        return SphericalHarmonics.compute(faces);
    }

    @Override
    public void clean() {
        if (envStaging != null) {
            envStaging.destroy();
            envStaging = null;
        }
        if (specular != null) {
            specular.destroy();
            specular = null;
        }
        super.clean();
    }

}
