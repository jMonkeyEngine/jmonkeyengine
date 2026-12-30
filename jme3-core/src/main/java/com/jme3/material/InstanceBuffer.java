package com.jme3.material;

import com.jme3.backend.FrameCycle;
import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.BufferType;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.math.FastMath;
import com.jme3.memory.MemoryAllocator;
import com.jme3.util.struct.Std430Struct;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-instance data of instanced draws, written anew every frame: an array of structs laid out
 * std430, for shaders to read from a storage buffer by instance index.
 * <p>
 * Each frame-in-flight slot of a {@link FrameCycle} has its own buffer, so writing this frame's
 * instances never races the device reading an earlier frame's. Elements are {@link #reserve(CommandBuffer, int)
 * reserved} in runs, and the first reservation of a frame discards the elements of the frame that
 * last used the slot. If a reservation does not fit, the slot moves to a larger buffer and the
 * reservation starts at its beginning; draws recorded earlier in the frame keep reading the old
 * buffer, which is destroyed once the slot comes around again and the device is done with it.
 * <p>
 * This is the {@link BufferDescription} to assign to the storage buffer descriptor. It describes
 * the whole buffer of the current slot, which a reservation may change, so descriptors should be
 * bound after reserving the elements a draw reads.
 *
 * @param <T> element struct type
 */
public class InstanceBuffer <T extends Std430Struct> implements BufferDescription {

    private final MemoryAllocator allocator;
    private final FrameCycle frames;
    private final T struct;
    private final int stride;
    private final Slot[] slots;

    /**
     * Creates an instance buffer.
     *
     * @param allocator allocates the buffers
     * @param frames cycle of frames in flight; the buffer of the current slot is written
     * @param struct reusable view bound to whichever element {@link #get(int)} is asked for; also
     *               determines the element layout
     * @param initialCapacity number of elements each slot initially has room for
     * @throws IllegalArgumentException if {@code struct} has no size, i.e. no fields
     */
    public InstanceBuffer(MemoryAllocator allocator, FrameCycle frames, T struct, int initialCapacity) {
        this.allocator = allocator;
        this.frames = frames;
        this.struct = struct;
        if (struct.size() <= 0) {
            throw new IllegalArgumentException(struct.getClass().getName()
                    + " has no size; add fields to it before creating an InstanceBuffer of it.");
        }
        // std430 array elements are as aligned as the struct, which pads itself to that alignment
        stride = FastMath.alignToPowerOfTwo(struct.size(), struct.alignment());
        slots = new Slot[frames.count()];
        for (int i = 0; i < slots.length; i++) {
            Slot s = slots[i] = new Slot();
            s.capacity = Math.max(initialCapacity, 1);
            s.buffer = createBuffer(s.capacity);
        }
    }

    /**
     * Reserves {@code count} consecutive elements in the current frame's buffer.
     *
     * @param count number of elements to reserve
     * @param cmd command buffer the elements are used by
     * @return index of the first reserved element
     */
    public int reserve(CommandBuffer cmd, int count) {
        Slot s = slot();
        if (s.length + count > s.capacity) {
            // draws already recorded this frame keep reading the current buffer
            s.buffer.flushCache(cmd);
            s.retired.add(s.buffer);
            s.capacity = Math.max(count, s.capacity + (s.capacity >> 1));
            s.buffer = createBuffer(s.capacity);
            s.length = 0;
        }
        int first = s.length;
        s.length += count;
        return first;
    }

    /**
     * Gets the element at {@code index} of the current frame's buffer.
     *
     * @param index index of a reserved element
     * @return this buffer's struct view, bound to the element
     */
    public T get(int index) {
        Slot s = slot();
        if (index < 0 || index >= s.length) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + s.length);
        }
        struct.bind(s.buffer, index * stride);
        return struct;
    }

    /**
     * Makes the elements written this frame visible to the device.
     *
     * @param cmd command buffer the elements are used by
     */
    public void flush(CommandBuffer cmd) {
        slot().buffer.flushCache(cmd);
    }

    /**
     * Destroys every buffer. Must not be called while the device may still read them.
     */
    public void destroy() {
        struct.unbind();
        for (Slot s : slots) {
            s.retire();
            s.buffer.destroy();
        }
    }

    /**
     * Unsupported: this manages its own buffers.
     */
    @Override
    public void bind(GpuBuffer buffer, int offset) {
        throw new UnsupportedOperationException("InstanceBuffer manages its own buffers and cannot be bound into another.");
    }

    @Override
    public void unbind() {}

    @Override
    public DataBuffer cache() {
        return slot().buffer.cache().range(0, size());
    }

    @Override
    public GpuBuffer getBuffer() {
        return slot().buffer;
    }

    @Override
    public int offset() {
        return 0;
    }

    @Override
    public int size() {
        return slot().capacity * stride;
    }

    /**
     * Gets the slot of the current frame, discarding what the frame that last used it wrote.
     */
    private Slot slot() {
        Slot s = slots[frames.current()];
        if (s.frame != frames.frame()) {
            // the frame that last used this slot is done on the device
            s.retire();
            s.length = 0;
            s.frame = frames.frame();
        }
        return s;
    }

    private GpuBuffer createBuffer(int capacity) {
        return allocator.createBuffer(BufferType.Streaming, capacity * stride, GpuBuffer.Role.Storage);
    }

    /**
     * The buffer of a frame-in-flight slot, and the buffers it outgrew while the frame that last
     * used it may still be reading them.
     */
    private static final class Slot {

        private final List<GpuBuffer> retired = new ArrayList<>();
        private GpuBuffer buffer;
        private int capacity;
        private int length;
        private long frame = -1;

        private void retire() {
            for (GpuBuffer b : retired) {
                b.destroy();
            }
            retired.clear();
        }

    }

}
