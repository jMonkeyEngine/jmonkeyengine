package com.jme3.buffer;

import com.jme3.memory.MemoryTracker;

import java.util.ArrayList;
import java.util.Collection;

/**
 * Regions to copy from one buffer to another.
 */
public class BufferCopy {

    private final Collection<Region> regions = new ArrayList<>();

    /**
     * Adds a region.
     *
     * @param srcOffset byte offset in the source
     * @param dstOffset byte offset in the destination
     * @param size size in bytes
     * @return {@code this}
     */
    public BufferCopy add(int srcOffset, int dstOffset, int size) {
        regions.add(new Region(srcOffset, dstOffset, size));
        return this;
    }

    /**
     * Adds a region.
     *
     * @param r region to add
     * @return {@code this}
     */
    public BufferCopy add(Region r) {
        regions.add(r);
        return this;
    }

    /**
     * Adds every region of another copy.
     *
     * @param cpy copy whose regions to add
     * @return {@code this}
     */
    public BufferCopy add(BufferCopy cpy) {
        regions.addAll(cpy.getRegions());
        return this;
    }

    /**
     * Adds a region for each range a tracker marked, at the same offset in both buffers.
     *
     * @param t tracker of the ranges to copy
     * @return {@code this}
     */
    public BufferCopy add(MemoryTracker t) {
        for (MemoryTracker.Island i : t) {
            regions.add(new Region(i.getStart(), i.getStart(), i.getSize()));
        }
        return this;
    }

    /**
     * Adds a region for each range a tracker marked, offset differently in each buffer.
     *
     * @param srcOffset offset added to each range in the source
     * @param dstOffset offset added to each range in the destination
     * @param tracker tracker of the ranges to copy
     * @return {@code this}
     */
    public BufferCopy add(int srcOffset, int dstOffset, MemoryTracker tracker) {
        for (MemoryTracker.Island i : tracker) {
            regions.add(new Region(srcOffset + i.getStart(), dstOffset + i.getStart(), i.getSize()));
        }
        return this;
    }

    /**
     * Adds a region copying as much as fits from one buffer offset to another.
     *
     * @param src source buffer
     * @param srcOffset byte offset in the source
     * @param dst destination buffer
     * @param dstOffset byte offset in the destination
     * @return {@code this}
     */
    public BufferCopy add(GpuBuffer src, int srcOffset, GpuBuffer dst, int dstOffset) {
        regions.add(new Region(srcOffset, dstOffset, Math.min(src.capacity() - srcOffset, dst.capacity() - dstOffset)));
        return this;
    }

    /**
     * Adds a region for each range a tracker marked, packed one after another in the destination.
     *
     * @param srcOffset offset added to each range in the source
     * @param dstOffset destination offset of the first range
     * @param tracker tracker of the ranges to copy
     * @return {@code this}
     */
    public BufferCopy addFlatten(int srcOffset, int dstOffset, MemoryTracker tracker) {
        for (MemoryTracker.Island i : tracker) {
            regions.add(new Region(srcOffset + i.getStart(), dstOffset, i.getSize()));
            dstOffset += i.getSize();
        }
        return this;
    }

    /**
     * Adds a region for each range a tracker marked, read packed one after another from the source.
     *
     * @param srcOffset source offset of the first range
     * @param dstOffset offset added to each range in the destination
     * @param tracker tracker of the ranges to copy
     * @return {@code this}
     */
    public BufferCopy addExpand(int srcOffset, int dstOffset, MemoryTracker tracker) {
        for (MemoryTracker.Island i : tracker) {
            regions.add(new Region(srcOffset, dstOffset + i.getStart(), i.getSize()));
            srcOffset += i.getSize();
        }
        return this;
    }

    /**
     * Returns the regions.
     *
     * @return regions
     */
    public Collection<Region> getRegions() {
        return regions;
    }

    /**
     * One region of a buffer copy.
     */
    public static class Region {

        private final int srcOffset, dstOffset;
        private final int size;

        /**
         * Creates a region.
         *
         * @param srcOffset byte offset in the source
         * @param dstOffset byte offset in the destination
         * @param size size in bytes
         */
        public Region(int srcOffset, int dstOffset, int size) {
            this.srcOffset = srcOffset;
            this.dstOffset = dstOffset;
            this.size = size;
        }

        /**
         * Returns the src offset.
         *
         * @return src offset
         */
        public int getSrcOffset() {
            return srcOffset;
        }

        /**
         * Returns the dst offset.
         *
         * @return dst offset
         */
        public int getDstOffset() {
            return dstOffset;
        }

        /**
         * Returns the size.
         *
         * @return size
         */
        public int getSize() {
            return size;
        }

    }

}
