/*
 * Copyright (c) 2009-2023 jMonkeyEngine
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
package com.jme3.environment;

import com.jme3.backend.Engine;
import com.jme3.environment.baker.IBLGLEnvBakerLight;
import com.jme3.light.LightProbe;
import com.jme3.math.Vector3f;
import com.jme3.texture.ImageTexture;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.material.experimental.ShadingTechnique;
import com.jme3.vulkan.scene.Scene;

import java.util.Collection;

/**
 * Bakes {@link LightProbe light probes} on the GPU with the
 * {@link com.jme3.environment.baker environment bakers}.
 *
 * @author Riccardo Balbo
 */
public class FastLightProbeFactory {

    private FastLightProbeFactory() {
    }

    /**
     * Bakes a LightProbe of {@code scene} as seen from {@code pos}. The probe is baked before
     * this returns: the commands are submitted to a command buffer of {@code pool}, and waited for.
     * The probe's prefiltered map belongs to the caller, who must destroy it once no longer used.
     *
     * @param engine the engine to bake with
     * @param frames the cycle of frames in flight the engine renders in
     * @param pool the pool to allocate the command buffer from, of a queue supporting graphics
     * @param scene the scene to bake
     * @param techniques the techniques rendering the scene, as a viewport renders them
     * @param size the size of the probe's maps
     * @param pos the position of the probe
     * @param frustumNear the near plane of the cameras baking the environment
     * @param frustumFar the far plane of the cameras baking the environment
     * @return the baked probe
     */
    public static LightProbe makeProbe(Engine engine, FrameCycle frames, CommandPool pool, Scene scene,
                                       Collection<Class<? extends ShadingTechnique>> techniques, int size,
                                       Vector3f pos, float frustumNear, float frustumFar) {
        IBLGLEnvBakerLight baker = new IBLGLEnvBakerLight(engine, frames, null, null, size, size);
        try {
            CommandBuffer cmd = pool.allocate(CommandBuffer.Level.Primary);
            cmd.beginRecording();
            try (Commands.Session s = Commands.start(cmd)) {
                baker.bakeEnvironment(cmd, scene, techniques, pos, frustumNear, frustumFar);
                baker.bakeSpecularIBL(cmd);
                baker.bakeSphericalHarmonicsCoefficients(cmd);
            }
            cmd.endRecording();
            cmd.submit();
            cmd.awaitCompletion(Long.MAX_VALUE); // effectively unbounded

            LightProbe probe = new LightProbe();
            probe.setPosition(pos);
            probe.setShCoeffs(baker.getSphericalHarmonicsCoefficients());
            ImageTexture specular = baker.detachSpecularIBL();
            probe.setPrefilteredMap(specular);
            probe.setNbMipMaps(specular.getImage().getMipLevels());
            probe.setReady(true);
            return probe;
        } finally {
            baker.clean();
        }
    }

}
