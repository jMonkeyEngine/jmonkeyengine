package com.jme3.memory;

import com.jme3.buffer.BufferCopy;

public interface MemoryTracker extends Iterable<MemoryTracker.Island> {

    void add(int start, int size);

    default void add(MemoryTracker tracker) {
        for (MemoryTracker.Island i : tracker) {
            add(i.getStart(), i.getSize());
        }
    }

    default void addDst(BufferCopy copy) {
        for (BufferCopy.Region r : copy.getRegions()) {
            add(r.getDstOffset(), r.getSize());
        }
    }

    void remove(int start, int size);

    void clear();

    int getNumIslands();

    int getNumCovered();

    boolean isEmpty();

    interface Island {

        int getStart();

        int getEnd();

        int getAvailableAfter(int limit);

        default int getSize() {
            return getEnd() - getStart();
        }

    }

}
