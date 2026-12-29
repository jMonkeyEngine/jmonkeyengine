package com.jme3.memory;

import java.util.Iterator;

/**
 * {@link MemoryTracker} that marks ranges of another tracker, offset into it. Queries are not
 * supported.
 */
public class SliceMemoryTracker implements MemoryTracker {

    private final MemoryTracker tracker;
    private final int offset, size;

    /**
     * Creates a slice.
     *
     * @param tracker parent tracker
     * @param offset offset in the parent
     * @param size size of the slice
     */
    public SliceMemoryTracker(MemoryTracker tracker, int offset, int size) {
        this.tracker = tracker;
        this.offset = offset;
        this.size = size;
    }

    /**
     * Returns the parent tracker.
     *
     * @return parent tracker
     */
    public MemoryTracker getParentTracker() {
        return tracker;
    }

    /**
     * Returns the offset.
     *
     * @return offset
     */
    public int getOffset() {
        return offset;
    }

    /**
     * Returns the size.
     *
     * @return size
     */
    public int getSize() {
        return size;
    }

    @Override
    public void add(int start, int size) {
        tracker.add(offset + start, size);
    }

    @Override
    public void remove(int start, int size) {
        tracker.remove(offset + start, size);
    }

    @Override
    public void clear() {
        tracker.remove(offset, size);
    }

    @Override
    public int getNumIslands() {
        throw new UnsupportedOperationException();
    }

    @Override
    public int getNumCovered() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isEmpty() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Iterator<Island> iterator() {
        throw new UnsupportedOperationException();
    }
}
