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

import com.jme3.vulkan.buffer.GpuBuffer;

/**
 * Creates {@link Light lights} and holds their properties in a data buffer, from which
 * shaders read them. A light writes its properties straight into the data buffer of the
 * light buffer that created it.
 * <p>
 * Lights are stored contiguously: valid lights are indexed from 0 to {@link #size()}
 * exclusive, and {@link Light#remove() removing} a light may change the indices of others.
 * The layout of the {@link #getBuffer() device buffer} is up to the implementation.
 * <p>
 * Light buffers are not thread safe.
 */
public interface LightBuffer extends Iterable<Light> {

    /**
     * Creates a light of {@code type}, with the implementation's default properties, and adds
     * it to this buffer.
     *
     * @param type light type
     * @return the new light
     * @throws UnsupportedOperationException if this buffer cannot hold lights of {@code type}
     */
    Light create(Light.Type type);

    default Light createDirectional() {
        return create(Light.Type.Directional);
    }

    default Light createPoint() {
        return create(Light.Type.Point);
    }

    default Light createSpot() {
        return create(Light.Type.Spot);
    }

    default Light createAmbient() {
        return create(Light.Type.Ambient);
    }

    /**
     * Gets the light at {@code index}.
     *
     * @param index light index, from 0 to {@link #size()} exclusive
     * @return the light
     */
    Light get(int index);

    /**
     * @return the number of lights in this buffer
     */
    int size();

    /**
     * Removes every light from this buffer, all of which become invalid.
     */
    void clear();

    /**
     * Gets the device buffer shaders read the lights from, up to date with every change made
     * to the lights so far. The returned buffer may differ from frame to frame, and whenever
     * the buffer grows, so it should be gotten again each time it is bound.
     *
     * @return the device buffer
     */
    GpuBuffer getBuffer();

    /**
     * Destroys the buffers of this light buffer, invalidating every light. It must not be used
     * afterward.
     */
    void destroy();

}
