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
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

/**
 * A light source of a scene's {@link Lights}, which {@link Lights#create created} it. A light
 * holds its own properties, and each change to one is reported to the
 * {@link LightListener listeners} of its {@link Lights} as the {@link Property} changed, so that
 * whoever needs the lights on the device, such as a shading technique, keeps them in whatever
 * format it reads them in.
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
 * methods other than {@link #isValid()} and {@link #getLights()} throw.
 * <p>
 * Lights are not thread safe.
 */
public final class Light {

    /**
     * Describes the light type.
     */
    public enum Type {

        /**
         * Light from a direction, with no position.
         */
        Directional(0),
        /**
         * Light from a point, in every direction.
         */
        Point(1),
        /**
         * Light from a point, in a cone.
         */
        Spot(2),
        /**
         * Light from everywhere.
         */
        Ambient(3),
        /**
         * Light probe; not supported by {@link Light}.
         */
        Probe(4);

        private final int typeId;

        Type(int type) {
            this.typeId = type;
        }

        /**
         * Returns the id of the type.
         *
         * @return the id of the type, as shaders see it
         */
        public int getId() {
            return typeId;
        }

    }

    /**
     * The properties of a light, each reported to {@link LightListener listeners} when it changes.
     */
    public enum Property {

        /**
         * The {@link #getType() type}.
         */
        Type,
        /**
         * The {@link #getColor(ColorRGBA) color}.
         */
        Color,
        /**
         * The {@link #getPosition(Vector3f) position}.
         */
        Position,
        /**
         * The {@link #getDirection(Vector3f) direction}.
         */
        Direction,
        /**
         * The {@link #getRadius() radius}.
         */
        Radius,
        /**
         * The {@link #getInnerAngle() inner} and {@link #getOuterAngle() outer} angles, which
         * change together.
         */
        Angles

    }

    private static final float DEFAULT_ANGLE = FastMath.QUARTER_PI;

    private final Lights lights;
    int id;     // -1 once removed
    int index;  // index in the lights' list, which changes as other lights are removed
    private Type type;
    private final ColorRGBA color = new ColorRGBA(ColorRGBA.White);
    private final Vector3f position = new Vector3f();
    private final Vector3f direction = new Vector3f(Vector3f.UNIT_Z);
    private float radius = 1f;
    private float innerAngle = DEFAULT_ANGLE;
    private float outerAngle = DEFAULT_ANGLE;

    Light(Lights lights, int id, Type type) {
        checkType(type);
        this.lights = lights;
        this.id = id;
        this.type = type;
    }

    /**
     * Copies every property of {@code src}, without reporting the changes. Only for lights not
     * yet added.
     */
    void copy(Light src) {
        type = src.type;
        color.set(src.color);
        position.set(src.position);
        direction.set(src.direction);
        radius = src.radius;
        innerAngle = src.innerAngle;
        outerAngle = src.outerAngle;
    }

    /**
     * Returns the lights this light belongs to.
     *
     * @return the lights this light belongs to
     */
    public Lights getLights() {
        return lights;
    }

    /**
     * Gets the id of this light, which is unique among the valid lights of its {@link Lights} and
     * stays the same until it is removed, after which the id may be given to a new light. Ids
     * are small and reused, so they can index arrays of per-light data.
     *
     * @return the id, from 0 to {@link Lights#getIdCapacity()} exclusive
     */
    public int getId() {
        checkValid();
        return id;
    }

    /**
     * Tests whether this light has not been removed.
     *
     * @return false once this light has been {@link #remove() removed}
     */
    public boolean isValid() {
        return id >= 0;
    }

    /**
     * Removes this light from its {@link Lights}, after which it no longer lights anything. Does
     * nothing if it was already removed.
     */
    public void remove() {
        if (id >= 0) {
            lights.remove(this);
        }
    }

    /**
     * Sets the type.
     *
     * @param type light type, not {@link Type#Probe}
     * @return this light
     * @throws UnsupportedOperationException if {@code type} is {@link Type#Probe}
     */
    public Light setType(Type type) {
        checkValid();
        checkType(type);
        if (this.type != type) {
            this.type = type;
            lights.changed(this, Property.Type);
        }
        return this;
    }

    /**
     * Returns the type.
     *
     * @return type
     */
    public Type getType() {
        checkValid();
        return type;
    }

    /**
     * Sets the color of this light, in linear space. The color may exceed 1, to make the light
     * brighter.
     *
     * @param color color (not null, unaffected)
     * @return this light
     */
    public Light setColor(ColorRGBA color) {
        checkValid();
        if (!this.color.equals(color)) {
            this.color.set(color);
            lights.changed(this, Property.Color);
        }
        return this;
    }

    /**
     * Sets the color, keeping the alpha.
     *
     * @param r red
     * @param g green
     * @param b blue
     * @return this light
     */
    public Light setColor(float r, float g, float b) {
        return setColor(new ColorRGBA(r, g, b, getColor().a));
    }

    /**
     * Returns the color.
     *
     * @param store color to store the result in
     * @return {@code store}
     */
    public ColorRGBA getColor(ColorRGBA store) {
        checkValid();
        return store.set(color);
    }

    /**
     * Returns the color.
     *
     * @return new color
     */
    public ColorRGBA getColor() {
        return getColor(new ColorRGBA());
    }

    /**
     * Sets the position.
     *
     * @param position world position (not null, unaffected)
     * @return this light
     */
    public Light setPosition(Vector3f position) {
        checkValid();
        if (!this.position.equals(position)) {
            this.position.set(position);
            lights.changed(this, Property.Position);
        }
        return this;
    }

    /**
     * Sets the position.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @param z z coordinate
     * @return this light
     */
    public Light setPosition(float x, float y, float z) {
        return setPosition(new Vector3f(x, y, z));
    }

    /**
     * Returns the position.
     *
     * @param store vector to store the result in
     * @return {@code store}
     */
    public Vector3f getPosition(Vector3f store) {
        checkValid();
        return store.set(position);
    }

    /**
     * Returns the position.
     *
     * @return new vector
     */
    public Vector3f getPosition() {
        return getPosition(new Vector3f());
    }

    /**
     * Sets the direction this light shines in, which is stored normalized.
     *
     * @param direction world direction (not null, not zero, unaffected)
     * @return this light
     */
    public Light setDirection(Vector3f direction) {
        checkValid();
        float length = direction.length();
        if (!(length > 0f) || Float.isInfinite(length)) {
            throw new IllegalArgumentException("Light direction must be finite and not zero: " + direction);
        }
        float x = direction.x / length, y = direction.y / length, z = direction.z / length;
        if (this.direction.x != x || this.direction.y != y || this.direction.z != z) {
            this.direction.set(x, y, z);
            lights.changed(this, Property.Direction);
        }
        return this;
    }

    /**
     * Sets the direction.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return this light
     */
    public Light setDirection(float x, float y, float z) {
        return setDirection(new Vector3f(x, y, z));
    }

    /**
     * Returns the direction.
     *
     * @param store vector to store the result in
     * @return {@code store}
     */
    public Vector3f getDirection(Vector3f store) {
        checkValid();
        return store.set(direction);
    }

    /**
     * Returns the direction.
     *
     * @return new vector
     */
    public Vector3f getDirection() {
        return getDirection(new Vector3f());
    }

    /**
     * Sets the distance beyond which this light has no effect.
     *
     * @param radius radius (greater than 0)
     * @return this light
     */
    public Light setRadius(float radius) {
        checkValid();
        if (!(radius > 0f)) {
            throw new IllegalArgumentException("Light radius must be greater than 0: " + radius);
        }
        if (this.radius != radius) {
            this.radius = radius;
            lights.changed(this, Property.Radius);
        }
        return this;
    }

    /**
     * Returns the radius.
     *
     * @return radius
     */
    public float getRadius() {
        checkValid();
        return radius;
    }

    /**
     * Sets the angle from this light's direction within which a spot light shines at full
     * intensity.
     *
     * @param innerAngle angle in radians, from 0 to the {@link #getOuterAngle() outer angle}
     * @return this light
     */
    public Light setInnerAngle(float innerAngle) {
        return setAngles(innerAngle, getOuterAngle());
    }

    /**
     * Sets the angle from this light's direction beyond which a spot light does not shine.
     *
     * @param outerAngle angle in radians, from the {@link #getInnerAngle() inner angle} to
     *                   less than π/2
     * @return this light
     */
    public Light setOuterAngle(float outerAngle) {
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
    public Light setAngles(float inner, float outer) {
        checkValid();
        if (!(inner >= 0f && inner <= outer && outer < FastMath.HALF_PI)) {
            throw new IllegalArgumentException("Spot angles must satisfy 0 <= inner <= outer < pi/2: inner="
                    + inner + ", outer=" + outer);
        }
        if (innerAngle != inner || outerAngle != outer) {
            innerAngle = inner;
            outerAngle = outer;
            lights.changed(this, Property.Angles);
        }
        return this;
    }

    /**
     * Sets both angles of a spot light to {@code angle}, giving it a hard edge.
     *
     * @param angle angle in radians
     * @return this light
     */
    public Light setAngles(float angle) {
        return setAngles(angle, angle);
    }

    /**
     * Sets the angles of a spot light to {@code inner} and {@code inner + add}.
     *
     * @param inner inner angle in radians
     * @param add difference between the outer and inner angles
     * @return this light
     */
    public Light setAnglesAdd(float inner, float add) {
        return setAngles(inner, inner + add);
    }

    /**
     * Returns the inner angle of a spot light.
     *
     * @return angle in radians
     */
    public float getInnerAngle() {
        checkValid();
        return innerAngle;
    }

    /**
     * Returns the outer angle of a spot light.
     *
     * @return angle in radians
     */
    public float getOuterAngle() {
        checkValid();
        return outerAngle;
    }

    @Override
    public String toString() {
        return isValid() ? "Light[" + type + ", id=" + id + "]" : "Light[removed]";
    }

    private void checkValid() {
        if (id < 0) {
            throw new IllegalStateException("Light was removed.");
        }
    }

    static void checkType(Type type) {
        if (type == null) {
            throw new NullPointerException("Light type cannot be null.");
        }
        if (type == Type.Probe) {
            throw new UnsupportedOperationException("Light probes are not lights of a scene's Lights.");
        }
    }

}
