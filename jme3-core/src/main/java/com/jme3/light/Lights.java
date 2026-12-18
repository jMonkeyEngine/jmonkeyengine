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
package com.jme3.light;

import com.jme3.vulkan.scene.Component;
import com.jme3.vulkan.scene.Scene;

import java.util.Objects;

/**
 * The lights of a {@link Scene}, held in a {@link LightBuffer}. Every light in the buffer
 * lights the whole scene.
 * <p>
 * The component must be {@link #attach attached} with its buffer before it is gotten:
 * <pre>{@code
 * Lights lights = Lights.attach(scene, new PackedLightBuffer(allocator, frames, 16));
 * Light sun = lights.getBuffer().createDirectional().setDirection(-1f, -2f, -1f);
 * ...
 * Lights.get(scene).getBuffer().getBuffer(); // bind for rendering
 * }</pre>
 */
public class Lights implements Component {

    private final LightBuffer buffer;

    /**
     * @param buffer buffer holding the lights (not null)
     */
    public Lights(LightBuffer buffer) {
        this.buffer = Objects.requireNonNull(buffer, "Light buffer cannot be null.");
    }

    /**
     * Attaches the lights held in {@code buffer} to {@code scene}.
     *
     * @param scene scene to light
     * @param buffer buffer holding the lights (not null)
     * @return the component
     * @throws IllegalStateException if {@code scene} already has lights held in another buffer
     */
    public static Lights attach(Scene scene, LightBuffer buffer) {
        Objects.requireNonNull(buffer, "Light buffer cannot be null.");
        Lights lights = scene.getComponent(Lights.class, s -> new Lights(buffer));
        if (lights.buffer != buffer) {
            throw new IllegalStateException("Scene already has lights held in another buffer.");
        }
        return lights;
    }

    /**
     * Gets the lights of {@code scene}.
     *
     * @param scene scene
     * @return the component
     * @throws IllegalStateException if no lights were {@link #attach attached} to {@code scene}
     */
    public static Lights get(Scene scene) {
        return scene.getComponent(Lights.class, s -> {
            throw new IllegalStateException("No lights are attached to the scene.");
        });
    }

    /**
     * @return the buffer holding the lights
     */
    public LightBuffer getBuffer() {
        return buffer;
    }

}
