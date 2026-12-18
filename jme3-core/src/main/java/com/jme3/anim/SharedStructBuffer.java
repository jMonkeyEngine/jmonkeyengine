package com.jme3.anim;

import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructLayout;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.tracking.BufferTracker;
import com.jme3.vulkan.buffer.tracking.ExactBufferTracker;

/**
 * Growable std430 storage buffer of structs shared by many users, each of which holds a
 * contiguous range of elements. The buffer is replaced when it grows, so it should be bound by
 * its {@link #getList() list} rather than by its current buffer.
 *
 * @param <T> element struct
 */
public class SharedStructBuffer <T extends Struct> {

    private final StructList<T> list;

    /**
     * Ranges of {@link #list} acquired by users, in elements. Everything else within the length
     * of {@link #list} is free.
     */
    private final BufferTracker used = new ExactBufferTracker();

    public SharedStructBuffer(T struct, int initialCapacity, MemoryAllocator allocator) {
        list = new StructList<>(struct, initialCapacity,
                bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Storage));
        list.setupLayout(StructLayout.std430, allocator.getMinStorageOffsetAlignment());
    }

    /**
     * Acquires the first free range large enough for {@code count} elements, extending the
     * length of the buffer if there is none.
     *
     * @param count number of elements
     * @return index of the first element of the range
     */
    int acquire(int count) {
        // the gap before each used range, or after the last one
        int start = 0;
        for (BufferTracker.Island i : used) {
            if (i.getStart() - start >= count) {
                break;
            }
            start = i.getEnd();
        }
        used.add(start, count);
        list.ensureLength(start + count);
        return start;
    }

    /**
     * Frees a range acquired with {@link #acquire(int)}.
     *
     * @param start index of the first element of the range
     * @param count number of elements
     */
    void release(int start, int count) {
        used.remove(start, count);
    }

    /**
     * Binds the list's struct to element {@code i}, through which the element is written.
     *
     * @param i element index
     * @return the bound struct
     */
    T index(int i) {
        return list.index(i);
    }

    /**
     * Flushes written elements to the device.
     */
    void flush() {
        list.getBuffer().flushCache();
    }

    StructList<T> getList() {
        return list;
    }

}
