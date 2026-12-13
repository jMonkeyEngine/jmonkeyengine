/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
 * Abstract class for representing a light source.
 * <p>
 * All light source types have a color.
 */
public class Light {

    /**
     * Describes the light type.
     */
    public enum Type {

        Directional(0),
        Point(1),
        Spot(2),
        Ambient(3),
        Probe(4);

        private final int typeId;

        Type(int type){
            this.typeId = type;
        }

        public int getId(){
            return typeId;
        }

    }

    private static final float INITIAL_ANGLE = FastMath.PI * 0.25f;

    public static Light directional() {
        return new Light(Type.Directional);
    }

    public static Light point() {
        return new Light(Type.Point);
    }

    public static Light spot() {
        return new Light(Type.Spot);
    }

    public static Light ambient() {
        return new Light(Type.Ambient);
    }

    private Type type;
    private final ColorRGBA color = new ColorRGBA(1, 1, 1, 1);
    private final Vector3f position = new Vector3f();
    private final Vector3f direction = new Vector3f(0, 0, 1);
    private float radius = 1f;
    private float innerAngle = INITIAL_ANGLE;
    private float outerAngle = INITIAL_ANGLE;

    public Light(Type type) {
        this.type = type;
    }

    public Light setType(Type type) {
        this.type = type;
        return this;
    }

    public Light setColor(ColorRGBA color) {
        this.color.set(color);
        return this;
    }

    public Light setColor(float r, float g, float b) {
        this.color.set(r, g, b, this.color.a);
        return this;
    }

    public Light setPosition(Vector3f position) {
        this.position.set(position);
        return this;
    }

    public Light setPosition(float x, float y, float z) {
        this.position.set(x, y, z);
        return this;
    }

    public Light setDirection(Vector3f direction) {
        this.direction.set(direction);
        return this;
    }

    public Light setDirection(float x, float y, float z) {
        this.direction.set(x, y, z);
        return this;
    }

    public Light setRadius(float radius) {
        this.radius = radius;
        return this;
    }

    public Light setInnerAngle(float innerAngle) {
        this.innerAngle = innerAngle;
        return this;
    }

    public Light setOuterAngle(float outerAngle) {
        this.outerAngle = outerAngle;
        return this;
    }

    public Light setAngles(float angles) {
        innerAngle = angles;
        outerAngle = angles;
        return this;
    }

    public Light setAngles(float inner, float outer) {
        innerAngle = inner;
        outerAngle = outer;
        return this;
    }

    public Light setAnglesAdd(float inner, float add) {
        innerAngle = inner;
        outerAngle = inner + add;
        return this;
    }

    public Type getType() {
        return type;
    }

    public ColorRGBA getColor() {
        return color;
    }

    public Vector3f getPosition() {
        return position;
    }

    public Vector3f getDirection() {
        return direction;
    }

    public float getRadius() {
        return radius;
    }

    public float getInnerAngle() {
        return innerAngle;
    }

    public float getOuterAngle() {
        return outerAngle;
    }

}
