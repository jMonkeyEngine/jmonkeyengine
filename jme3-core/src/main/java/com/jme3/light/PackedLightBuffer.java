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
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std430Struct;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.shadergen.vars.Flt;
import com.jme3.vulkan.shadergen.vars.Int;
import com.jme3.vulkan.shadergen.struct.ShaderStructs;
import com.jme3.vulkan.shadergen.vars.Vec3;
import com.jme3.vulkan.shadergen.vars.Vec4;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A {@link LightBuffer} packing every light into four vec4s of a std430 storage buffer, which
 * shaders read through a {@link Block}:
 * <pre>
 * struct {
 *     int count;          // number of lights
 *     vec4 data[];        // 4 per light:
 *         // [4i]     color.rgb, color.a
 *         // [4i + 1] position.xyz, radius
 *         // [4i + 2] direction.xyz, type id
 *         // [4i + 3] cos(inner angle), cos(outer angle), inner angle, outer angle
 * }
 * </pre>
 * Lights write into a data buffer in host memory. Each frame in flight has a device buffer of
 * its own, which {@link #getBuffer()} brings up to date with the data buffer if the lights
 * changed since that frame's buffer was last brought up to date, so lights may be changed at
 * any time without racing frames the device is still rendering.
 */
public class PackedLightBuffer implements LightBuffer {

    /**
     * Number of vec4s each light takes.
     */
    public static final int VEC4S_PER_LIGHT = 4;

    private static final int HEADER = 16;
    private static final int STRIDE = VEC4S_PER_LIGHT * 16;
    private static final int COLOR = 0;
    private static final int POSITION = 16;
    private static final int RADIUS = 28;
    private static final int DIRECTION = 32;
    private static final int TYPE = 44;
    private static final int COS_INNER = 48;
    private static final int COS_OUTER = 52;
    private static final int INNER = 56;
    private static final int OUTER = 60;

    private static final float DEFAULT_ANGLE = FastMath.QUARTER_PI;
    private static final Light.Type[] TYPES = Light.Type.values();

    private final MemoryAllocator allocator;
    private final FrameCycle frames;
    private ByteBuffer data;
    private Light[] lights;
    private int count = 0;
    private final GpuBuffer[] slots;
    private final long[] slotVersions;
    private long version = 0;
    private boolean destroyed = false;

    /**
     * @param allocator allocates the device buffers
     * @param frames cycle of frames in flight, one device buffer being kept for each
     * @param initialCapacity number of lights there is room for before the buffers grow
     */
    public PackedLightBuffer(MemoryAllocator allocator, FrameCycle frames, int initialCapacity) {
        this.allocator = allocator;
        this.frames = frames;
        int capacity = Math.max(initialCapacity, 1);
        data = MemoryUtil.memCalloc(HEADER + capacity * STRIDE);
        lights = new Light[capacity];
        slots = new GpuBuffer[frames.count()];
        slotVersions = new long[slots.length];
        Arrays.fill(slotVersions, -1);
    }

    @Override
    public Light create(com.jme3.light.Light.Type type) {
        checkType(type);
        checkNotDestroyed();
        if (count == lights.length) {
            grow(count + (count >> 1) + 1);
        }
        Light light = new Light(count);
        lights[count++] = light;
        data.putInt(0, count);
        light.setColor(ColorRGBA.White);
        light.setPosition(Vector3f.ZERO);
        light.setRadius(1f);
        light.setDirection(Vector3f.UNIT_Z);
        light.setAngles(DEFAULT_ANGLE, DEFAULT_ANGLE);
        light.setType(type);
        return light;
    }

    @Override
    public Light get(int index) {
        if (index < 0 || index >= count) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for count " + count);
        }
        return lights[index];
    }

    @Override
    public int count() {
        return count;
    }

    @Override
    public void clear() {
        for (int i = 0; i < count; i++) {
            lights[i].index = -1;
            lights[i] = null;
        }
        count = 0;
        data.putInt(0, 0);
        version++;
    }

    @Override
    public GpuBuffer getBuffer() {
        checkNotDestroyed();
        int slot = frames.current();
        GpuBuffer buffer = slots[slot];
        if (buffer == null || buffer.capacity() < data.capacity()) {
            if (buffer != null) {
                buffer.destroy();
            }
            buffer = slots[slot] = allocator.createBuffer(BufferType.Streaming, data.capacity(),
                    Flag.of(GpuBuffer.Role.Storage));
            slotVersions[slot] = -1;
        }
        if (slotVersions[slot] != version) {
            ByteBuffer dst = buffer.cache().getBytes();
            MemoryUtil.memCopy(MemoryUtil.memAddress0(data), MemoryUtil.memAddress0(dst), size());
            buffer.flushCache();
            slotVersions[slot] = version;
        }
        return buffer;
    }

    @Override
    public void destroy() {
        if (destroyed) {
            return;
        }
        clear();
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) {
                slots[i].destroy();
                slots[i] = null;
            }
        }
        MemoryUtil.memFree(data);
        data = null;
        destroyed = true;
    }

    @Override
    public Iterator<com.jme3.light.Light> iterator() {
        return new Iterator<com.jme3.light.Light>() {

            private int next = 0;
            private Light last;

            @Override
            public boolean hasNext() {
                return next < count;
            }

            @Override
            public com.jme3.light.Light next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return last = lights[next++];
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
     * Gets the data buffer the lights write into, holding the header and every light. The
     * device buffers are brought up to date from it.
     *
     * @return the data buffer, which is replaced when it grows
     */
    public ByteBuffer getData() {
        checkNotDestroyed();
        return data;
    }

    /**
     * Describes the {@link #getBuffer() current device buffer} to descriptors from its start.
     *
     * @return 0
     */
    @Override
    public int offset() {
        return 0;
    }

    /**
     * Gets the number of bytes of the device buffers shaders read: the header and every light.
     *
     * @return size of the lights' data in bytes
     */
    @Override
    public int size() {
        return HEADER + count * STRIDE;
    }

    /**
     * @return the number of lights there is room for before the buffers grow
     */
    public int capacity() {
        return lights.length;
    }

    private void grow(int capacity) {
        data = MemoryUtil.memRealloc(data, HEADER + capacity * STRIDE);
        lights = Arrays.copyOf(lights, capacity);
        // the device buffers are replaced as each frame gets them
    }

    private void remove(Light light) {
        int index = light.index;
        int last = --count;
        if (index != last) {
            // the last light fills the gap, so the lights stay contiguous
            MemoryUtil.memCopy(MemoryUtil.memAddress0(data) + HEADER + (long) last * STRIDE,
                    MemoryUtil.memAddress0(data) + HEADER + (long) index * STRIDE, STRIDE);
            lights[index] = lights[last];
            lights[index].index = index;
        }
        lights[last] = null;
        light.index = -1;
        data.putInt(0, count);
        version++;
    }

    private void checkNotDestroyed() {
        if (destroyed) {
            throw new IllegalStateException("Light buffer is destroyed.");
        }
    }

    private static void checkType(com.jme3.light.Light.Type type) {
        if (type == null) {
            throw new NullPointerException("Light type cannot be null.");
        }
        if (type == com.jme3.light.Light.Type.Probe) {
            throw new UnsupportedOperationException("Light probes are not stored in light buffers.");
        }
    }

    /**
     * A light stored in this buffer, at an index that changes as other lights are removed.
     */
    public class Light implements com.jme3.light.Light {

        private int index;

        private Light(int index) {
            this.index = index;
        }

        private int offset(int field) {
            if (index < 0) {
                throw new IllegalStateException("Light was removed from its buffer.");
            }
            return HEADER + index * STRIDE + field;
        }

        private void put(int field, float value) {
            data.putFloat(offset(field), value);
            version++;
        }

        private void put(int field, float x, float y, float z) {
            int p = offset(field);
            data.putFloat(p, x).putFloat(p + 4, y).putFloat(p + 8, z);
            version++;
        }

        private float getFloat(int field) {
            return data.getFloat(offset(field));
        }

        /**
         * Gets the index of this light within its buffer, which changes when other lights
         * are removed.
         *
         * @return the index
         */
        public int getIndex() {
            return index;
        }

        @Override
        public PackedLightBuffer getBuffer() {
            return PackedLightBuffer.this;
        }

        @Override
        public boolean isValid() {
            return index >= 0;
        }

        @Override
        public void remove() {
            if (index >= 0) {
                PackedLightBuffer.this.remove(this);
            }
        }

        @Override
        public Light setType(Type type) {
            checkType(type);
            put(TYPE, type.getId());
            return this;
        }

        @Override
        public Type getType() {
            return TYPES[(int) getFloat(TYPE)];
        }

        @Override
        public Light setColor(ColorRGBA color) {
            int p = offset(COLOR);
            data.putFloat(p, color.r).putFloat(p + 4, color.g).putFloat(p + 8, color.b).putFloat(p + 12, color.a);
            version++;
            return this;
        }

        @Override
        public ColorRGBA getColor(ColorRGBA store) {
            int p = offset(COLOR);
            return store.set(data.getFloat(p), data.getFloat(p + 4), data.getFloat(p + 8), data.getFloat(p + 12));
        }

        @Override
        public Light setPosition(Vector3f position) {
            put(POSITION, position.x, position.y, position.z);
            return this;
        }

        @Override
        public Vector3f getPosition(Vector3f store) {
            int p = offset(POSITION);
            return store.set(data.getFloat(p), data.getFloat(p + 4), data.getFloat(p + 8));
        }

        @Override
        public Light setDirection(Vector3f direction) {
            float length = direction.length();
            if (!(length > 0f) || Float.isInfinite(length)) {
                throw new IllegalArgumentException("Light direction must be finite and not zero: " + direction);
            }
            put(DIRECTION, direction.x / length, direction.y / length, direction.z / length);
            return this;
        }

        @Override
        public Vector3f getDirection(Vector3f store) {
            int p = offset(DIRECTION);
            return store.set(data.getFloat(p), data.getFloat(p + 4), data.getFloat(p + 8));
        }

        @Override
        public Light setRadius(float radius) {
            if (!(radius > 0f)) {
                throw new IllegalArgumentException("Light radius must be greater than 0: " + radius);
            }
            put(RADIUS, radius);
            return this;
        }

        @Override
        public float getRadius() {
            return getFloat(RADIUS);
        }

        @Override
        public Light setAngles(float inner, float outer) {
            if (!(inner >= 0f && inner <= outer && outer < FastMath.HALF_PI)) {
                throw new IllegalArgumentException("Spot angles must satisfy 0 <= inner <= outer < pi/2: inner="
                        + inner + ", outer=" + outer);
            }
            int p = offset(COS_INNER);
            data.putFloat(p, FastMath.cos(inner)).putFloat(p + 4, FastMath.cos(outer))
                    .putFloat(p + 8, inner).putFloat(p + 12, outer);
            version++;
            return this;
        }

        @Override
        public float getInnerAngle() {
            return getFloat(INNER);
        }

        @Override
        public float getOuterAngle() {
            return getFloat(OUTER);
        }

        @Override
        public String toString() {
            return isValid() ? "Light[" + getType() + ", index=" + index + "]" : "Light[removed]";
        }

    }

    /**
     * The storage block shaders read a {@link PackedLightBuffer} through, with accessors for
     * the properties of each light.
     */
    public static class Block extends Std430Struct {

        public final IntField count = add(new IntField());
        public final RuntimeArrayField<Vec4Field> data = add(new RuntimeArrayField<>(new Vec4Field()));

        private Vec4 vector(Int light, int component) {
            return ShaderStructs.var(ShaderStructs.index(data,
                    new Int(String.format("(%s*%d+%d)", light, VEC4S_PER_LIGHT, component))));
        }

        /**
         * @return number of lights
         */
        public Int count() {
            return ShaderStructs.var(count);
        }

        public Vec3 color(Int light) {
            return vector(light, 0).xyz();
        }

        public Vec3 position(Int light) {
            return vector(light, 1).xyz();
        }

        public Flt radius(Int light) {
            return vector(light, 1).w();
        }

        public Vec3 direction(Int light) {
            return vector(light, 2).xyz();
        }

        /**
         * @return the {@link com.jme3.light.Light.Type#getId() type id}
         */
        public Int type(Int light) {
            return new Int(String.format("int(%s)", vector(light, 2).w()));
        }

        public Flt cosInnerAngle(Int light) {
            return vector(light, 3).x();
        }

        public Flt cosOuterAngle(Int light) {
            return vector(light, 3).y();
        }

    }

}
