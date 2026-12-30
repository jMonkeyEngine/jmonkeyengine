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

import com.jme3.math.Vector3f;
import com.jme3.image.Texture;
import com.jme3.commands.CommandBuffer;

/**
 * An environment baker for IBL, that uses spherical harmonics for irradiance.
 *
 * @author Riccardo Balbo
 */
public interface IBLEnvBakerLight extends EnvBaker {

    /**
     * Records baking the specular map from the environment map, which must have been baked.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     * @see IBLEnvBaker#getSpecularIBL()
     */
    void bakeSpecularIBL(CommandBuffer cmd);

    /**
     * Records what computing the spherical harmonics coefficients of the environment map needs,
     * which must have been baked. The coefficients are read back to the host, so they can only
     * be {@link #getSphericalHarmonicsCoefficients() gotten} once {@code cmd} has finished
     * executing.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     */
    void bakeSphericalHarmonicsCoefficients(CommandBuffer cmd);

    /**
     * Returns the specular cube map.
     *
     * @return the prefiltered specular cube map
     * @see IBLEnvBaker#getSpecularIBL()
     */
    Texture getSpecularIBL();

    /**
     * Gets the spherical harmonics coefficients last baked, prepared for shaders with
     * {@link SphericalHarmonics#prepare}. The command buffer they were baked in must have
     * finished executing.
     *
     * @return the 9 coefficients, or null if never baked
     */
    Vector3f[] getSphericalHarmonicsCoefficients();

}
