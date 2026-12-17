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

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;

/**
 * A light source whose properties are stored in the data buffer of the {@link LightBuffer}
 * that {@link LightBuffer#create created} it. Setters write straight into that buffer and
 * getters read from it, so a light holds no copy of its own properties.
 * <p>
 * Positions and directions are in world space. Which properties a light uses depends on its
 * {@link Type type}:
 * <ul>
 *     <li>{@link Type#Directional}: color and direction;</li>
 *     <li>{@link Type#Point}: color, position and radius;</li>
 *     <li>{@link Type#Spot}: color, position, radius, direction and angles;</li>
 *     <li>{@link Type#Ambient}: color.</li>
 * </ul>
 * Once {@link #remove() removed}, a light is no longer {@link #isValid() valid}, and its
 * methods other than {@link #isValid()} and {@link #getBuffer()} throw.
 */
public interface Light {

    /**
     * Describes the light type.
     */
    enum Type {

        Directional(0),
        Point(1),
        Spot(2),
        Ambient(3),
        Probe(4);

        private final int typeId;

        Type(int type) {
            this.typeId = type;
        }

        /**
         * @return the id of the type, as shaders see it
         */
        public int getId() {
            return typeId;
        }

    }

    /**
     * @return the buffer this light is stored in
     */
    LightBuffer getBuffer();

    /**
     * @return false once this light has been {@link #remove() removed} from its buffer
     */
    boolean isValid();

    /**
     * Removes this light from its buffer, after which it no longer lights anything. Does
     * nothing if it was already removed.
     */
    void remove();

    Light setType(Type type);

    Type getType();

    /**
     * Sets the color of this light, in linear space. The color may exceed 1, to make the light
     * brighter.
     *
     * @param color color (not null, unaffected)
     * @return this light
     */
    Light setColor(ColorRGBA color);

    default Light setColor(float r, float g, float b) {
        return setColor(new ColorRGBA(r, g, b, getColor().a));
    }

    ColorRGBA getColor(ColorRGBA store);

    default ColorRGBA getColor() {
        return getColor(new ColorRGBA());
    }

    /**
     * @param position world position (not null, unaffected)
     * @return this light
     */
    Light setPosition(Vector3f position);

    default Light setPosition(float x, float y, float z) {
        return setPosition(new Vector3f(x, y, z));
    }

    Vector3f getPosition(Vector3f store);

    default Vector3f getPosition() {
        return getPosition(new Vector3f());
    }

    /**
     * Sets the direction this light shines in, which is stored normalized.
     *
     * @param direction world direction (not null, not zero, unaffected)
     * @return this light
     */
    Light setDirection(Vector3f direction);

    default Light setDirection(float x, float y, float z) {
        return setDirection(new Vector3f(x, y, z));
    }

    Vector3f getDirection(Vector3f store);

    default Vector3f getDirection() {
        return getDirection(new Vector3f());
    }

    /**
     * Sets the distance beyond which this light has no effect.
     *
     * @param radius radius (greater than 0)
     * @return this light
     */
    Light setRadius(float radius);

    float getRadius();

    /**
     * Sets the angle from this light's direction within which a spot light shines at full
     * intensity.
     *
     * @param innerAngle angle in radians, from 0 to the {@link #getOuterAngle() outer angle}
     * @return this light
     */
    default Light setInnerAngle(float innerAngle) {
        return setAngles(innerAngle, getOuterAngle());
    }

    /**
     * Sets the angle from this light's direction beyond which a spot light does not shine.
     *
     * @param outerAngle angle in radians, from the {@link #getInnerAngle() inner angle} to
     *                   less than π/2
     * @return this light
     */
    default Light setOuterAngle(float outerAngle) {
        return setAngles(getInnerAngle(), outerAngle);
    }

    /**
     * Sets the inner and outer angles of a spot light at once.
     *
     * @param inner inner angle in radians, from 0 to {@code outer}
     * @param outer outer angle in radians, less than π/2
     * @return this light
     * @see #setInnerAngle(float)
     * @see #setOuterAngle(float)
     */
    Light setAngles(float inner, float outer);

    /**
     * Sets both angles of a spot light to {@code angle}, giving it a hard edge.
     *
     * @param angle angle in radians
     * @return this light
     */
    default Light setAngles(float angle) {
        return setAngles(angle, angle);
    }

    /**
     * Sets the angles of a spot light to {@code inner} and {@code inner + add}.
     *
     * @param inner inner angle in radians
     * @param add difference between the outer and inner angles
     * @return this light
     */
    default Light setAnglesAdd(float inner, float add) {
        return setAngles(inner, inner + add);
    }

    float getInnerAngle();

    float getOuterAngle();

}
