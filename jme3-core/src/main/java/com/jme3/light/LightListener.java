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

/**
 * Listens to the lights of a scene's {@link Lights}: told of each light added and removed, and
 * of the exact {@link Light.Property property} of a light that changed, so that it can keep its
 * own copy of the lights, e.g. a device buffer in the format a shading technique reads.
 * <p>
 * The light passed is valid during each call, and its properties already have their new values,
 * except that {@link #onLightRemoved} is called after the light becomes invalid.
 */
public interface LightListener {

    /**
     * Called when {@code light} is added, and for each light already present when this
     * listener is {@link Lights#addListener added}.
     *
     * @param light light added
     */
    void onLightAdded(Light light);

    /**
     * Called when {@code property} of {@code light} changes value.
     *
     * @param light light changed
     * @param property property changed, whose new value can be read from {@code light}
     */
    void onLightChanged(Light light, Light.Property property);

    /**
     * Called when {@code light} is removed. The light is no longer valid, so its properties cannot
     * be read, but its {@code id}, as {@link #onLightAdded} saw it, may be given to the next light
     * added.
     *
     * @param light light removed
     * @param id id {@code light} had
     */
    void onLightRemoved(Light light, int id);

}
