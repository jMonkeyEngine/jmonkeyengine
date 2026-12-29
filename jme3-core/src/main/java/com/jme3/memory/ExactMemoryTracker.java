package com.jme3.memory;

import java.util.Iterator;

/**
 * {@link MemoryTracker} that tracks exact byte ranges as a sorted list of disjoint islands.
 */
public class ExactMemoryTracker implements MemoryTracker {

    private final Island head = new Island(0, 0);
    private int count = 0;

    @Override
    public void add(int offset, int size) {
        if (size <= 0) return;
        Island add = new Island(offset, offset + size);
        Island prev = head;
        // islands are kept sorted, so add belongs before the first island it ends below
        for (Island i = head.next; i != null; prev = i, i = i.next) {
            if (add.end < i.start) {
                i.insertBeforeUnchecked(add);
                return;
            }
            if (i.addAndMergeUp(add)) return;
        }
        prev.insertAfterUnchecked(add);
    }

    @Override
    public void remove(int offset, int size) {
        if (size <= 0) return;
        Island erasure = new Island(offset, offset + size);
        for (Island i = head.next; i != null; i = i.next) {
            i.remove(erasure);
        }
    }

    @Override
    public void clear() {
        head.next = null;
        count = 0;
    }

    @Override
    public int getNumIslands() {
        return count;
    }

    @Override
    public int getNumCovered() {
        int coverage = 0;
        for (MemoryTracker.Island i : this) {
            coverage += i.getSize();
        }
        return coverage;
    }

    @Override
    public boolean isEmpty() {
        return head.next == null;
    }

    @Override
    public Iterator<MemoryTracker.Island> iterator() {
        return new IteratorImpl(head);
    }

    /**
     * Covered range, linked to its neighbors.
     */
    protected class Island implements MemoryTracker.Island {

        private int start, end;
        private Island next, prev;

        private Island(int start, int end) {
            this.start = start;
            this.end = end;
        }

        private Island(Island i) {
            this.start = i.start;
            this.end = i.end;
        }

        @Override
        public int getStart() {
            return start;
        }

        @Override
        public int getEnd() {
            return end;
        }

        @Override
        public int getSize() {
            return end - start;
        }

        @Override
        public int getAvailableAfter(int limit) {
            if (end >= limit) return 0;
            if (next == null) return limit - end;
            return next.start - end;
        }

        /**
         * Merges a range into this island, or inserts a copy before it if the range is wholly
         * below.
         *
         * @param i range
         * @return true if merged or inserted
         */
        public boolean mergeOrCopyBelowUnchecked(Island i) {
            if (i.end < start) {
                insertBeforeUnchecked(new Island(i));
                return true;
            }
            if (i.start <= end) {
                start = Math.min(start, i.start);
                end = Math.max(end, i.end);
                return true;
            }
            return false;
        }

        /**
         * Inserts an island before this one.
         *
         * @param i island
         */
        public void insertBeforeUnchecked(Island i) {
            i.prev = prev;
            i.next = this;
            prev.next = i;
            prev = i;
            count++;
        }

        /**
         * Inserts an island after this one.
         *
         * @param i island
         */
        public void insertAfterUnchecked(Island i) {
            if (next != null) {
                i.next = next;
                next.prev = i;
            }
            i.prev = this;
            next = i;
            count++;
        }

        /**
         * Unlinks this island.
         */
        public void remove() {
            prev.next = next;
            if (next != null) next.prev = prev;
            count--;
        }

        /**
         * Removes a range from this island, splitting it if needed.
         *
         * @param i range to remove
         * @return true if they overlapped
         */
        public boolean remove(Island i) {
            if (i.end <= start || i.start >= end) {
                return false; // no overlap
            }
            if (i.start > start && i.end < end) {
                splitUnchecked(i.start, i.end); // erasure in middle
            } else if (i.start <= start && i.end >= end) {
                remove(); // erasure encompassing
            } else if (i.start <= start && i.end >= start) {
                start = i.end; // remove top
            } else {
                end = i.start; // remove bottom
            }
            return true;
        }

        /**
         * Splits this island around a gap.
         *
         * @param lowerEnd end of the lower part
         * @param upperStart start of the upper part
         */
        public void splitUnchecked(int lowerEnd, int upperStart) {
            Island i = new Island(upperStart, end);
            end = lowerEnd;
            insertAfterUnchecked(i);
        }

        /**
         * Merges an overlapping range into this island, then absorbs following islands it reaches.
         *
         * @param i range
         * @return true if they overlapped
         */
        public boolean addAndMergeUp(Island i) {
            if (i.start <= end && i.end >= start) {
                start = Math.min(start, i.start);
                end = Math.max(end, i.end);
                for (; next != null; next = next.next) {
                    if (end >= next.start) {
                        end = Math.max(end, next.end);
                        if (next.next != null) {
                            next.next.prev = this;
                        }
                        count--;
                    } else break;
                }
                return true;
            }
            return false;
        }

    }

    private static class IteratorImpl implements Iterator<MemoryTracker.Island> {

        private Island current;

        public IteratorImpl(Island current) {
            this.current = current;
        }

        @Override
        public boolean hasNext() {
            return current.next != null;
        }

        @Override
        public Island next() {
            return current = current.next;
        }

    }

}
