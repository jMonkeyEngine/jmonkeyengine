package com.jme3.memory;

import com.jme3.buffer.BufferCopy;

/**
 * Records which byte ranges of a buffer are marked, such as ranges needing upload.
 */
public interface MemoryTracker extends Iterable<MemoryTracker.Island> {

    /**
     * Marks a range.
     *
     * @param start first byte
     * @param size number of bytes
     */
    void add(int start, int size);

    /**
     * Marks every range another tracker marks.
     *
     * @param tracker tracker to copy
     */
    default void add(MemoryTracker tracker) {
        for (MemoryTracker.Island i : tracker) {
            add(i.getStart(), i.getSize());
        }
    }

    /**
     * Marks the destination range of each region of a copy.
     *
     * @param copy copy
     */
    default void addDst(BufferCopy copy) {
        for (BufferCopy.Region r : copy.getRegions()) {
            add(r.getDstOffset(), r.getSize());
        }
    }

    /**
     * Unmarks a range.
     *
     * @param start first byte
     * @param size number of bytes
     */
    void remove(int start, int size);

    /**
     * Unmarks everything.
     */
    void clear();

    /**
     * Returns the number of disjoint marked ranges.
     *
     * @return island count
     */
    int getNumIslands();

    /**
     * Returns the number of marked bytes.
     *
     * @return bytes marked
     */
    int getNumCovered();

    /**
     * Tests whether nothing is marked.
     *
     * @return true if empty
     */
    boolean isEmpty();

    /**
     * Contiguous marked range.
     */
    interface Island {

        /**
         * Returns the first byte.
         *
         * @return start
         */
        int getStart();

        /**
         * Returns the byte after the last.
         *
         * @return end
         */
        int getEnd();

        /**
         * Returns the unmarked bytes after this range, up to the next range or a limit.
         *
         * @param limit limit
         * @return bytes available
         */
        int getAvailableAfter(int limit);

        /**
         * Returns the size.
         *
         * @return number of bytes
         */
        default int getSize() {
            return getEnd() - getStart();
        }

    }

}
