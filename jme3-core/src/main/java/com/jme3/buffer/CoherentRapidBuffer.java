package com.jme3.buffer;

import com.jme3.backend.FrameCycle;
import com.jme3.commands.CommandBuffer;
import com.jme3.memory.MemoryAllocator;
import com.jme3.memory.MemoryProp;
import com.jme3.memory.MemoryTracker;
import com.jme3.memory.NullMemoryTracker;
import com.jme3.util.Flag;
import com.jme3.util.destruction.ResourceLifecycle;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Iterator;

/**
 * {@link GpuBuffer} with one streaming copy per frame in flight, written through a single host
 * cache.
 *
 * <p>Changes to the cache are tracked for each copy, so flushing brings the current frame's copy up
 * to date with every change made since that copy was last flushed. Like {@link RapidBuffer}, it
 * relies on the {@link FrameCycle} to only return a slot once the device is done with it.
 */
public class CoherentRapidBuffer implements GpuBuffer {

    private final FrameCycle frames;
    private final GpuBuffer[] buffers;
    private final DataBuffer cache;

    /**
     * Creates a buffer, allocating a streaming copy per frame.
     *
     * @param allocator allocates the copies
     * @param frames frame cycle choosing the current copy
     * @param capacity capacity in bytes
     * @param roles uses of the buffer
     */
    public CoherentRapidBuffer(MemoryAllocator allocator, FrameCycle frames, int capacity, Flag<Role> roles) {
        this.frames = frames;
        this.buffers = new GpuBuffer[frames.count()];
        this.cache = new DataBuffer(ByteBuffer.allocate(capacity).order(ByteOrder.nativeOrder()), new MultiTracker());
        for (int i = 0; i < buffers.length; i++) {
            buffers[i] = allocator.createBuffer(BufferType.Streaming, capacity, roles);
        }
    }

    /**
     * Creates a buffer from existing copies.
     *
     * @param frames frame cycle choosing the current copy
     * @param buffers one buffer per frame slot, of equal capacity
     */
    public CoherentRapidBuffer(FrameCycle frames, GpuBuffer[] buffers) {
        assert buffers.length == frames.count();
        this.frames = frames;
        this.buffers = buffers;
        this.cache = new DataBuffer(ByteBuffer.wrap(new byte[buffers[0].capacity()]).order(ByteOrder.nativeOrder()));
    }

    @Override
    public void flushCache(CommandBuffer cmd) {
        GpuBuffer current = buffers[frames.current()];
        cache.copyTo(current.cache(), new BufferCopy().add(current.cache().getTracker()));
        current.flushCache(cmd);
        current.cache().getTracker().clear();
    }

    @Override
    public void invalidateCache(CommandBuffer cmd) {
        GpuBuffer current = buffers[frames.current()];
        current.invalidateCache(cmd);
        current.cache().copyAllTo(cache);
        for (GpuBuffer b : buffers) {
            b.cache().getTracker().add(0, cache.capacity());
        }
    }

    @Override
    public int capacity() {
        return cache.capacity();
    }

    @Override
    public int offset() {
        return buffers[frames.current()].offset();
    }

    @Override
    public long getHandle() {
        return buffers[frames.current()].getHandle();
    }

    @Override
    public Flag<Role> getRoles() {
        return buffers[frames.current()].getRoles();
    }

    @Override
    public Flag<MemoryProp> getMemoryProperties() {
        return buffers[frames.current()].getMemoryProperties();
    }

    @Override
    public DataBuffer cache() {
        return cache;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return buffers[frames.current()].getLifecycle();
    }

    private class MultiTracker implements MemoryTracker {

        @Override
        public void add(int start, int size) {
            for (GpuBuffer b : buffers) {
                b.cache().getTracker().add(start, size);
            }
        }

        @Override
        public void remove(int start, int size) {
            for (GpuBuffer b : buffers) {
                b.cache().getTracker().remove(start, size);
            }
        }

        @Override
        public void clear() {
            for (GpuBuffer b : buffers) {
                b.cache().getTracker().clear();
            }
        }

        @Override
        public int getNumIslands() {
            return 0;
        }

        @Override
        public int getNumCovered() {
            return 0;
        }

        @Override
        public boolean isEmpty() {
            return true;
        }

        @Override
        public Iterator<Island> iterator() {
            return NullMemoryTracker.ITERATOR;
        }

    }

}
