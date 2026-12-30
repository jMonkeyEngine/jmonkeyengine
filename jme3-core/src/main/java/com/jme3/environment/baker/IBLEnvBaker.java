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

import com.jme3.image.Texture;
import com.jme3.commands.CommandBuffer;

/**
 * An environment baker, but this one is for Image Based Lighting: it bakes the specular and
 * irradiance cube maps of the environment map, and the BRDF lookup table.
 *
 * @author Riccardo Balbo
 */
public interface IBLEnvBaker extends EnvBaker {

    /**
     * Records rendering the split sum BRDF lookup table, which depends on nothing but its size.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     * @return the BRDF lookup table, indexed by (N·V, roughness), with the scale and bias of the
     *         Fresnel term in red and green
     */
    Texture genBRTF(CommandBuffer cmd);

    /**
     * Records baking the irradiance map from the environment map, which must have been baked.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     */
    void bakeIrradiance(CommandBuffer cmd);

    /**
     * Records baking the specular map from the environment map, which must have been baked.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     */
    void bakeSpecularIBL(CommandBuffer cmd);

    /**
     * Gets the prefiltered specular cube map: mip level {@code m} of {@code n} is filtered for
     * the roughness {@code (m / (n - 1))²}.
     *
     * @return the specular cube map
     */
    Texture getSpecularIBL();

    /**
     * Returns the irradiance cube map.
     *
     * @return the diffuse irradiance cube map
     */
    Texture getIrradiance();

}
