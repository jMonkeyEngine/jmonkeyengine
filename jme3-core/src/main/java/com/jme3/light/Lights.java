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

import com.jme3.scene.Component;
import com.jme3.scene.Scene;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * The lights of a {@link Scene}, each of which lights the whole scene.
 * <p>
 * The scene only holds the lights' properties: it does not depend on how they reach the device.
 * Whoever needs them there, such as a shading technique, {@link #addListener listens} to the
 * lights and is told of each light added and removed, and of each {@link Light.Property property}
 * changed, so that it can keep its own copy in whatever format it reads, e.g. a
 * {@link PackedLightBuffer}. Different listeners may keep the same lights in different formats.
 * <pre>{@code
 * Lights lights = Lights.get(scene);
 * Light sun = lights.createDirectional().setDirection(-1f, -2f, -1f);
 * PackedLightBuffer buffer = new PackedLightBuffer(allocator, frames, 16);
 * lights.addListener(buffer);
 * }</pre>
 * Lights are not thread safe.
 */
public class Lights implements Component, Iterable<Light> {

    private final List<Light> lights = new ArrayList<>();
    private final BitSet ids = new BitSet();
    private final List<LightListener> listeners = new ArrayList<>();

    private Lights() {}

    /**
     * Gets the lights of {@code scene}, creating them, without any light, if needed.
     *
     * @param scene scene
     * @return the scene's lights
     */
    public static Lights get(Scene scene) {
        return scene.getComponent(Lights.class, s -> new Lights());
    }

    /**
     * Creates a light of {@code type}, white, at the origin, with a radius of 1, shining along +Z,
     * and with spot angles of π/4, and tells the listeners it was added.
     *
     * @param type light type, not {@link Light.Type#Probe}
     * @return the new light
     * @throws UnsupportedOperationException if {@code type} is {@link Light.Type#Probe}
     */
    public Light create(Light.Type type) {
        return add(new Light(this, ids.nextClearBit(0), type));
    }

    /**
     * Creates a directional light.
     *
     * @return the new light
     */
    public Light createDirectional() {
        return create(Light.Type.Directional);
    }

    /**
     * Creates a point light.
     *
     * @return the new light
     */
    public Light createPoint() {
        return create(Light.Type.Point);
    }

    /**
     * Creates a spot light.
     *
     * @return the new light
     */
    public Light createSpot() {
        return create(Light.Type.Spot);
    }

    /**
     * Creates an ambient light.
     *
     * @return the new light
     */
    public Light createAmbient() {
        return create(Light.Type.Ambient);
    }

    /**
     * Gets the light at {@code index}. Lights are indexed from 0 to {@link #count()} exclusive,
     * and removing a light may change the indices of others; see {@link Light#getId()} for an
     * index that does not change.
     *
     * @param index light index
     * @return the light
     */
    public Light get(int index) {
        return lights.get(index);
    }

    /**
     * Returns the number of lights.
     *
     * @return the number of lights
     */
    public int count() {
        return lights.size();
    }

    /**
     * Gets the number of ids lights may have: every valid light's {@link Light#getId() id} is less.
     *
     * @return one more than the highest id in use, or 0 if there are no lights
     */
    public int getIdCapacity() {
        return ids.length();
    }

    /**
     * Removes every light, all of which become invalid.
     */
    public void clear() {
        for (int i = lights.size() - 1; i >= 0; i--) {
            remove(lights.get(i));
        }
    }

    /**
     * Adds {@code listener}, and tells it of every light present as if each was just added. Does
     * nothing if it was added already.
     *
     * @param listener listener to add (not null)
     */
    public void addListener(LightListener listener) {
        Objects.requireNonNull(listener, "Light listener cannot be null.");
        if (!listeners.contains(listener)) {
            listeners.add(listener);
            for (int i = 0; i < lights.size(); i++) {
                listener.onLightAdded(lights.get(i));
            }
        }
    }

    /**
     * Removes {@code listener}, which is told nothing more, not even that the lights it knows of
     * are gone.
     *
     * @param listener listener to remove
     */
    public void removeListener(LightListener listener) {
        listeners.remove(listener);
    }

    /**
     * Iterates over the lights by index. The iterator's {@link Iterator#remove() remove}
     * removes the light last returned, as {@link Light#remove()} does.
     */
    @Override
    public Iterator<Light> iterator() {
        return new Iterator<Light>() {

            private int next = 0;
            private Light last;

            @Override
            public boolean hasNext() {
                return next < lights.size();
            }

            @Override
            public Light next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return last = lights.get(next++);
            }

            @Override
            public void remove() {
                if (last == null || !last.isValid()) {
                    throw new IllegalStateException();
                }
                // the last light takes the place of the removed one, and is visited next
                last.remove();
                last = null;
                next--;
            }

        };
    }

    /**
     * Adds a copy of every light of {@code src}'s lights.
     */
    @Override
    public void merge(Scene src, int[] nodes) {
        Lights other = get(src);
        if (other == null || other == this) {
            return;
        }
        for (Light l : other.lights) {
            Light copy = new Light(this, ids.nextClearBit(0), l.getType());
            copy.copy(l);
            add(copy);
        }
    }

    private Light add(Light light) {
        light.index = lights.size();
        lights.add(light);
        ids.set(light.id);
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).onLightAdded(light);
        }
        return light;
    }

    void remove(Light light) {
        int index = light.index;
        int last = lights.size() - 1;
        // the last light fills the gap, so the lights stay contiguous
        Light moved = lights.remove(last);
        if (index != last) {
            lights.set(index, moved);
            moved.index = index;
        }
        int id = light.id;
        light.id = -1;
        light.index = -1;
        ids.clear(id);
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).onLightRemoved(light, id);
        }
    }

    void changed(Light light, Light.Property property) {
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).onLightChanged(light, property);
        }
    }

}
