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
import com.jme3.texture.ImageTexture;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.material.experimental.ShadingTechnique;
import com.jme3.vulkan.scene.Scene;

import java.util.Collection;

/**
 * An environment baker to bake a 3d environment into a cube map.
 * <p>
 * Baking is recorded into a command buffer like any other rendering, so it happens when the
 * command buffer is submitted, and the baked textures are ready for whatever is recorded after.
 *
 * @author Riccardo Balbo
 */
public interface EnvBaker {

    /**
     * Records rendering {@code scene} into the {@link #getEnvMap() environment map}, from
     * {@code position}, one face at a time.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     * @param scene scene to render
     * @param techniques techniques to render the scene with, as a viewport renders them; nodes
     *                   are baked only if one of them renders the node
     * @param position position the environment is seen from
     * @param frustumNear distance to the near plane
     * @param frustumFar distance to the far plane
     */
    void bakeEnvironment(CommandBuffer cmd, Scene scene, Collection<Class<? extends ShadingTechnique>> techniques,
                         Vector3f position, float frustumNear, float frustumFar);

    /**
     * Gets the environment map, which is filled once {@link #bakeEnvironment baked}.
     *
     * @return the environment cube map, in linear color space
     */
    ImageTexture getEnvMap();

    /**
     * Destroys the textures and other resources of this baker. It must no longer be used, and
     * the command buffers it recorded into must have finished executing.
     */
    void clean();

}
