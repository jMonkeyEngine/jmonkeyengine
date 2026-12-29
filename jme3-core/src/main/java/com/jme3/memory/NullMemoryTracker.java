package com.jme3.memory;

import java.util.Iterator;

/**
 * {@link MemoryTracker} that marks nothing.
 */
public class NullMemoryTracker implements MemoryTracker {

    /** Shared instance. */
    public static final NullMemoryTracker INSTANCE = new NullMemoryTracker();
    /** Iterator over no islands. */
    public static final Iterator<Island> ITERATOR = new Iterator<Island>() {
        @Override
        public boolean hasNext() {
            return false;
        }
        @Override
        public Island next() {
            return null;
        }
    };

    @Override
    public void add(int start, int size) {}

    @Override
    public void remove(int start, int size) {}

    @Override
    public void clear() {}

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
        return ITERATOR;
    }

}
