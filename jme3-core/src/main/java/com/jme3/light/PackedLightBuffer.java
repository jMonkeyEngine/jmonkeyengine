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

import com.jme3.backend.FrameCycle;
import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.BufferType;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.memory.MemoryAllocator;
import com.jme3.shader.struct.ShaderStructs;
import com.jme3.shader.vars.Flt;
import com.jme3.shader.vars.Int;
import com.jme3.shader.vars.Vec3;
import com.jme3.shader.vars.Vec4;
import com.jme3.util.BufferUtils;
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std430Struct;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Keeps the {@link Lights} it {@link Lights#addListener listens} to packed into four vec4s per
 * light of a std430 storage buffer, which shaders read through a {@link Block}:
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
 * Each change to a light rewrites only the property that changed, in a data buffer in host
 * memory. Each frame in flight has a device buffer of its own, which {@link #update} brings up
 * to date with the data buffer if the lights changed since that frame's buffer was last brought
 * up to date, so lights may be changed at any time without racing frames the device is still
 * rendering. The lights are packed contiguously, in no particular order.
 * <p>
 * This is the {@link BufferDescription} to assign to the storage buffer descriptor; it describes
 * the device buffer of the current frame as last {@link #update updated}.
 */
public class PackedLightBuffer implements LightListener, BufferDescription {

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
    private static final int ANGLES = 48;

    private final MemoryAllocator allocator;
    private final FrameCycle frames;
    private final Slot[] slots;
    private final ColorRGBA tempColor = new ColorRGBA();
    private final Vector3f tempVector = new Vector3f();
    private ByteBuffer data;
    private int count = 0;
    // packed index + 1 of each light by id, 0 for none
    private int[] indexById = new int[0];
    // id of the light at each packed index
    private int[] idByIndex;
    private long version = 0;
    private boolean destroyed = false;

    /**
     * Creates a light buffer.
     *
     * @param allocator allocates the device buffers
     * @param frames cycle of frames in flight, one device buffer being kept for each
     * @param initialCapacity number of lights there is room for before the buffers grow
     */
    public PackedLightBuffer(MemoryAllocator allocator, FrameCycle frames, int initialCapacity) {
        this.allocator = allocator;
        this.frames = frames;
        int capacity = Math.max(initialCapacity, 1);
        data = BufferUtils.createByteBuffer(HEADER + capacity * STRIDE);
        idByIndex = new int[capacity];
        slots = new Slot[frames.count()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new Slot();
        }
    }

    @Override
    public void onLightAdded(Light light) {
        checkNotDestroyed();
        int id = light.getId();
        if (id < indexById.length && indexById[id] != 0) {
            throw new IllegalStateException(light + " was added already.");
        }
        if (count == idByIndex.length) {
            grow(count + (count >> 1) + 1);
        }
        if (id >= indexById.length) {
            indexById = Arrays.copyOf(indexById, Math.max(id + 1, indexById.length * 2));
        }
        int index = count++;
        indexById[id] = index + 1;
        idByIndex[index] = id;
        data.putInt(0, count);
        for (Light.Property p : Light.Property.values()) {
            write(light, index, p);
        }
        version++;
    }

    @Override
    public void onLightChanged(Light light, Light.Property property) {
        checkNotDestroyed();
        write(light, indexOf(light.getId()), property);
        version++;
    }

    @Override
    public void onLightRemoved(Light light, int id) {
        checkNotDestroyed();
        int index = indexOf(id);
        int last = --count;
        if (index != last) {
            // the last light fills the gap, so the lights stay contiguous
            long base = MemoryUtil.memAddress0(data) + HEADER;
            MemoryUtil.memCopy(base + (long) last * STRIDE, base + (long) index * STRIDE, STRIDE);
            int moved = idByIndex[last];
            idByIndex[index] = moved;
            indexById[moved] = index + 1;
        }
        indexById[id] = 0;
        data.putInt(0, count);
        version++;
    }

    /**
     * Brings the device buffer of the current frame up to date with the lights, and flushes it.
     * Called each frame before the lights are read, and before this is assigned to a descriptor.
     *
     * @param cmd command buffer the lights are read by
     */
    public void update(CommandBuffer cmd) {
        checkNotDestroyed();
        Slot s = slot();
        int size = HEADER + count * STRIDE;
        if (s.buffer == null || s.buffer.capacity() < size) {
            if (s.buffer != null) {
                // draws already recorded this frame keep reading the outgrown buffer
                s.retired.add(s.buffer);
            }
            s.buffer = allocator.createBuffer(BufferType.Streaming, data.capacity(), GpuBuffer.Role.Storage);
            s.version = -1;
        }
        if (s.version != version) {
            ByteBuffer dst = s.buffer.cache().getBytes();
            MemoryUtil.memCopy(MemoryUtil.memAddress0(data), MemoryUtil.memAddress0(dst), size);
            s.buffer.flushCache(cmd);
            s.version = version;
            s.size = size;
        }
    }

    /**
     * Gets the number of lights packed.
     *
     * @return number of lights
     */
    public int count() {
        return count;
    }

    /**
     * Gets the packed index of {@code light}, which changes as other lights are removed.
     *
     * @param light a valid light
     * @return the index, or -1 if {@code light} is not packed
     */
    public int indexOf(Light light) {
        int id = light.getId();
        return id < indexById.length ? indexById[id] - 1 : -1;
    }

    /**
     * Returns the light capacity.
     *
     * @return the number of lights there is room for before the buffers grow
     */
    public int capacity() {
        return idByIndex.length;
    }

    /**
     * Gets the data buffer holding the header and every light, from which the device buffers
     * are brought up to date.
     *
     * @return the data buffer, which is replaced when it grows
     */
    public ByteBuffer getData() {
        checkNotDestroyed();
        return data;
    }

    /**
     * Gets the device buffer of the current frame, as last {@link #update updated}.
     *
     * @return the device buffer
     * @throws IllegalStateException if the current frame's buffer was never updated
     */
    @Override
    public GpuBuffer getBuffer() {
        checkNotDestroyed();
        GpuBuffer buffer = slots[frames.current()].buffer;
        if (buffer == null) {
            throw new IllegalStateException("Light buffer must be updated before it is read.");
        }
        return buffer;
    }

    /**
     * @return 0
     */
    @Override
    public int offset() {
        return 0;
    }

    /**
     * Gets the number of bytes of the current frame's device buffer shaders read: the header and
     * every light, as of its last {@link #update update}.
     *
     * @return size in bytes
     */
    @Override
    public int size() {
        return slots[frames.current()].size;
    }

    /**
     * Unsupported: this manages its own device buffers.
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public void bind(GpuBuffer buffer, int offset) {
        throw new UnsupportedOperationException("PackedLightBuffer manages its own device buffers.");
    }

    @Override
    public void unbind() {}

    /**
     * Unsupported: the lights are written as they change.
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public DataBuffer cache() {
        throw new UnsupportedOperationException("PackedLightBuffer is written from its lights.");
    }

    /**
     * Destroys the device buffers. Must not be called while the device may still read them, and
     * this must not be used afterward; stop it {@link Lights#removeListener listening} first.
     */
    public void destroy() {
        if (destroyed) {
            return;
        }
        for (Slot s : slots) {
            s.retire();
            if (s.buffer != null) {
                s.buffer.destroy();
                s.buffer = null;
            }
        }
        data = null;
        destroyed = true;
    }

    private int indexOf(int id) {
        int index = id < indexById.length ? indexById[id] - 1 : -1;
        if (index < 0) {
            throw new IllegalStateException("No light with id " + id + " is packed.");
        }
        return index;
    }

    private void write(Light light, int index, Light.Property property) {
        int p = HEADER + index * STRIDE;
        switch (property) {
            case Type:
                data.putFloat(p + TYPE, light.getType().getId());
                break;
            case Color:
                ColorRGBA c = light.getColor(tempColor);
                data.putFloat(p + COLOR, c.r).putFloat(p + COLOR + 4, c.g)
                        .putFloat(p + COLOR + 8, c.b).putFloat(p + COLOR + 12, c.a);
                break;
            case Position:
                put(p + POSITION, light.getPosition(tempVector));
                break;
            case Direction:
                put(p + DIRECTION, light.getDirection(tempVector));
                break;
            case Radius:
                data.putFloat(p + RADIUS, light.getRadius());
                break;
            case Angles:
                float inner = light.getInnerAngle(), outer = light.getOuterAngle();
                data.putFloat(p + ANGLES, FastMath.cos(inner)).putFloat(p + ANGLES + 4, FastMath.cos(outer))
                        .putFloat(p + ANGLES + 8, inner).putFloat(p + ANGLES + 12, outer);
                break;
            default:
                throw new IllegalArgumentException("Unknown light property " + property);
        }
    }

    private void put(int p, Vector3f v) {
        data.putFloat(p, v.x).putFloat(p + 4, v.y).putFloat(p + 8, v.z);
    }

    private void grow(int capacity) {
        ByteBuffer grown = BufferUtils.createByteBuffer(HEADER + capacity * STRIDE);
        MemoryUtil.memCopy(MemoryUtil.memAddress0(data), MemoryUtil.memAddress0(grown), HEADER + count * STRIDE);
        data = grown;
        idByIndex = Arrays.copyOf(idByIndex, capacity);
        // the device buffers are replaced as each frame updates them
    }

    /**
     * Gets the slot of the current frame, destroying the buffers it outgrew once the frame that
     * last used it is done.
     */
    private Slot slot() {
        Slot s = slots[frames.current()];
        if (s.frame != frames.frame()) {
            s.retire();
            s.frame = frames.frame();
        }
        return s;
    }

    private void checkNotDestroyed() {
        if (destroyed) {
            throw new IllegalStateException("Light buffer is destroyed.");
        }
    }

    /**
     * The device buffer of a frame-in-flight slot, and the buffers it outgrew while the frame
     * that last used it may still be reading them.
     */
    private static final class Slot {

        private final List<GpuBuffer> retired = new ArrayList<>();
        private GpuBuffer buffer;
        private long version = -1;
        private long frame = -1;
        private int size = HEADER;

        private void retire() {
            for (GpuBuffer b : retired) {
                b.destroy();
            }
            retired.clear();
        }

    }

    /**
     * The storage block shaders read a {@link PackedLightBuffer} through, with accessors for
     * the properties of each light.
     */
    public static class Block extends Std430Struct {

        /** Number of lights. */
        public final IntField count = add(new IntField());
        /** Light data, {@code VEC4S_PER_LIGHT} vectors per light. */
        public final RuntimeArrayField<Vec4Field> data = add(new RuntimeArrayField<>(new Vec4Field()));

        private Vec4 vector(Int light, int component) {
            return ShaderStructs.var(ShaderStructs.index(data,
                    new Int(String.format("(%s*%d+%d)", light, VEC4S_PER_LIGHT, component))));
        }

        /**
         * Returns the number of lights.
         *
         * @return number of lights
         */
        public Int count() {
            return ShaderStructs.var(count);
        }

        /**
         * Returns a light's color.
         *
         * @param light light index
         * @return color
         */
        public Vec3 color(Int light) {
            return vector(light, 0).xyz();
        }

        /**
         * Returns a light's position.
         *
         * @param light light index
         * @return position
         */
        public Vec3 position(Int light) {
            return vector(light, 1).xyz();
        }

        /**
         * Returns a light's radius.
         *
         * @param light light index
         * @return radius
         */
        public Flt radius(Int light) {
            return vector(light, 1).w();
        }

        /**
         * Returns a light's direction.
         *
         * @param light light index
         * @return direction
         */
        public Vec3 direction(Int light) {
            return vector(light, 2).xyz();
        }

        /**
         * Returns a light's type.
         *
         * @param light light index
         * @return the {@link com.jme3.light.Light.Type#getId() type id}
         */
        public Int type(Int light) {
            return new Int(String.format("int(%s)", vector(light, 2).w()));
        }

        /**
         * Returns the cosine of a spot light's inner angle.
         *
         * @param light light index
         * @return cosine
         */
        public Flt cosInnerAngle(Int light) {
            return vector(light, 3).x();
        }

        /**
         * Returns the cosine of a spot light's outer angle.
         *
         * @param light light index
         * @return cosine
         */
        public Flt cosOuterAngle(Int light) {
            return vector(light, 3).y();
        }

    }

}
