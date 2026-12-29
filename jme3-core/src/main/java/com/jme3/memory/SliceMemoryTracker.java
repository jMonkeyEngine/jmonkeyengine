package com.jme3.memory;

import java.util.Iterator;

public class SliceMemoryTracker implements MemoryTracker {

    private final MemoryTracker tracker;
    private final int offset, size;

    public SliceMemoryTracker(MemoryTracker tracker, int offset, int size) {
        this.tracker = tracker;
        this.offset = offset;
        this.size = size;
    }

    public MemoryTracker getParentTracker() {
        return tracker;
    }

    public int getOffset() {
        return offset;
    }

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
