package com.jme3.scene;

import com.jme3.util.collections.IntComparator;
import com.jme3.util.collections.PowerSort;

import java.util.Arrays;
import java.util.function.IntPredicate;

/**
 * Ordered set of node ids to render, built to be kept from pass to pass without allocating.
 * <p>
 * Each node is in the list at most once. Membership is tracked with one bit per node id, so
 * {@link #contains(int)} is constant time and {@link #add(int)} skips nodes already present.
 * Instead of being cleared and refilled each pass, which would lose the order the previous pass
 * sorted the nodes in, the list is meant to be updated: {@link #removeIf(IntPredicate)} drops the
 * nodes no longer to be rendered while keeping the order of the rest, and {@link #add(int)} appends
 * the new ones, which the next sort places for little cost. E.g. with {@code visible} being this
 * pass's culled nodes:
 * <pre>{@code
 * list.removeIf(node -> !visible.contains(node));
 * visible.intStream().forEach(list::add);
 * }</pre>
 * <p>
 * Nodes are handed to techniques through {@link Section sections}: a section is a range of the
 * list that a technique may sort in place, and from which it {@link Section#partition(IntPredicate)
 * takes} the nodes it renders. Taking nodes moves them to the front of the section and advances the
 * section past them, so passing one section to each technique in turn gives each the nodes the
 * previous ones left, and leaves the range holding the nodes taken first, in the order they were
 * taken and left in, grouped by technique, followed by the nodes no technique took.
 * <p>
 * Techniques are expected to render the nodes they take in the order they leave them in, so the
 * order of the taken nodes is their render order. Kept for the next pass from a similar view, the
 * list is then already almost sorted, which powersort takes advantage of to sort it in close to
 * linear time:
 * <pre>{@code
 * RenderList.Section s = list.open(bucketStart, bucketEnd);
 * for (ShadingTechnique t : techniques) {
 *     t.render(cmd, vp, s);       // takes the nodes it renders, sorts and renders them
 * }
 * }</pre>
 * A section, and every section taken from it, stays usable until the list is modified or another
 * section is opened; using it afterwards throws.
 */
public final class RenderList {

    private static final int[] EMPTY = new int[0];
    private static final long[] EMPTY_BITS = new long[0];

    private int[] nodes;
    private int size = 0;
    private int[] scratch = EMPTY;
    private long[] members = EMPTY_BITS; // bit per node id

    /**
     * Creates a render list.
     */
    public RenderList() {
        this(64);
    }

    /**
     * Creates a render list.
     *
     * @param initialCapacity initial number of nodes it can hold
     */
    public RenderList(int initialCapacity) {
        nodes = initialCapacity > 0 ? new int[initialCapacity] : EMPTY;
    }

    /**
     * Appends {@code node} if it is not already in the list.
     *
     * @param node node id, at least 0
     * @return true if {@code node} was added
     */
    public boolean add(int node) {
        if (!addMember(node)) {
            return false;
        }
        if (size == nodes.length) {
            nodes = Arrays.copyOf(nodes, Math.max(16, size << 1));
        }
        nodes[size++] = node;
        return true;
    }

    /**
     * Removes every node {@code filter} accepts in one linear pass, keeping the order of the
     * remaining nodes. If {@code filter} throws, the nodes it has already accepted are removed
     * and the list stays consistent.
     *
     * @param filter accepts the nodes to remove
     * @return number of nodes removed
     */
    public int removeIf(IntPredicate filter) {
        int[] a = nodes;
        int write = 0, read = 0;
        try {
            for (; read < size; read++) {
                int node = a[read];
                if (filter.test(node)) {
                    removeMember(node);
                } else {
                    a[write++] = node;
                }
            }
        } finally {
            if (read < size) {
                // filter threw: keep the untested nodes
                System.arraycopy(a, read, a, write, size - read);
                write += size - read;
            }
            read = size - write;
            size = write;
        }
        return read;
    }

    /**
     * Returns the node at an index.
     *
     * @param index index
     * @return node id
     */
    public int get(int index) {
        checkIndex(index, size);
        return nodes[index];
    }

    /**
     * Returns the number of nodes.
     *
     * @return node count
     */
    public int size() {
        return size;
    }

    /**
     * Tests whether the list is empty.
     *
     * @return true if empty
     */
    public boolean isEmpty() {
        return size == 0;
    }

    /**
     * Removes every node, keeping all allocated memory. Clearing loses the order the nodes were
     * sorted in, so a list kept across passes should be updated with {@link #removeIf(IntPredicate)}
     * instead.
     */
    public void clear() {
        for (int i = 0; i < size; i++) {
            removeMember(nodes[i]);
        }
        size = 0;
    }

    /**
     * Tests whether a node is in the list.
     *
     * @param node node id
     * @return true if {@code node} is in the list
     */
    public boolean contains(int node) {
        int word = node >>> 6; // negative ids land far out of range
        return word < members.length && (members[word] & (1L << node)) != 0;
    }

    /**
     * Sets {@code node}'s membership bit.
     *
     * @return false if it was already set
     */
    private boolean addMember(int node) {
        if (node < 0) {
            throw new IllegalArgumentException("Node id must be at least 0: " + node);
        }
        int word = node >>> 6;
        if (word >= members.length) {
            members = Arrays.copyOf(members, Math.max(word + 1, members.length << 1));
        }
        long bit = 1L << node;
        if ((members[word] & bit) != 0) {
            return false;
        }
        members[word] |= bit;
        return true;
    }

    private void removeMember(int node) {
        members[node >>> 6] &= ~(1L << node);
    }

    /**
     * Opens a section over {@code [fromIndex, toIndex)} to hand to techniques. The returned object
     * is reused by every call, so it, and every section taken from it, is only valid until the next
     * call or until the list is modified.
     *
     * @param fromIndex index of the section's first node
     * @param toIndex index after the section's last node
     * @return the open section
     */
    public Section section(int fromIndex, int toIndex) {
        checkRange(fromIndex, toIndex);
        return new Section(fromIndex, toIndex - fromIndex);
    }

    /**
     * Opens a section covering the whole list.
     *
     * @return section
     */
    public Section section() {
        return new Section(0, size);
    }

    /**
     * Grows the scratch array to fit both sorting and partitioning {@code length} nodes.
     */
    private void ensureScratch(int length) {
        int required = Math.max(length, PowerSort.scratchLength(length));
        if (scratch.length < required) {
            // grow geometrically so a slowly growing scene doesn't reallocate every frame
            scratch = new int[Math.max(required, Math.min(scratch.length << 1, nodes.length))];
        }
    }

    private void checkRange(int fromIndex, int toIndex) {
        if (fromIndex < 0 || toIndex > size || fromIndex > toIndex) {
            throw new IndexOutOfBoundsException("from " + fromIndex + ", to " + toIndex + ", size " + size);
        }
    }

    private static void checkIndex(int index, int length) {
        if (index < 0 || index >= length) {
            throw new IndexOutOfBoundsException("index " + index + ", length " + length);
        }
    }

    /**
     * Range of a {@link RenderList} handed to one technique. Indices are relative to the start
     * of the section. The technique {@link #partition(IntPredicate) takes} the nodes it renders out
     * of the section, may reorder them freely (with {@link #sort} or {@link #swap}), and renders
     * them in the order it leaves them in.
     * <p>
     * Taking nodes splits a section: the nodes taken move to the front of the section and are
     * returned as a new section, and the section itself then starts after them, so it no longer
     * contains them. A technique can take one group of nodes after another (e.g. one per pipeline
     * or pass), each from what the earlier ones left, and sections taken from a section can be split
     * the same way. Every section stays usable until the list is modified or another section is
     * opened.
     */
    public final class Section {

        private int from, length; // absolute list indices

        private Section(int from, int length) {
            this.from = from;
            this.length = length;
        }

        /**
         * Returns the size of this section.
         *
         * @return number of nodes in this section
         */
        public int size() {
            return length;
        }

        /**
         * Tests whether this section is empty.
         *
         * @return true if empty
         */
        public boolean isEmpty() {
            return length == 0;
        }

        /**
         * Returns a node of this section.
         *
         * @param index index within this section
         * @return node at {@code index}
         */
        public int get(int index) {
            checkIndex(index, length);
            return nodes[from + index];
        }

        /**
         * Stably sorts the whole section with powersort.
         *
         * @param comparator node order
         */
        public void sort(IntComparator comparator) {
            sort(0, length, comparator);
        }

        /**
         * Stably sorts {@code [fromIndex, toIndex)} of this section with powersort, e.g. to sort
         * each pipeline's group separately.
         *
         * @param fromIndex section index of the first node to sort
         * @param toIndex section index after the last node to sort
         * @param comparator node order
         */
        public void sort(int fromIndex, int toIndex, IntComparator comparator) {
            if (fromIndex < 0 || toIndex > length || fromIndex > toIndex) {
                throw new IndexOutOfBoundsException("from " + fromIndex + ", to " + toIndex + ", length " + length);
            }
            ensureScratch(toIndex - fromIndex);
            PowerSort.sort(nodes, from + fromIndex, from + toIndex, comparator, scratch);
        }

        /**
         * Swaps two nodes of this section.
         *
         * @param i index of the first node
         * @param j index of the second node
         */
        public void swap(int i, int j) {
            checkIndex(i, length);
            checkIndex(j, length);
            int t = nodes[from + i];
            nodes[from + i] = nodes[from + j];
            nodes[from + j] = t;
        }

        /**
         * Takes the nodes {@code filter} accepts out of this section, as a new section. The accepted
         * nodes are stably moved to the front of this section, which is then advanced past them, so
         * afterwards this section holds only the rejected nodes, in the order they had. Index
         * {@code i} of the new section is index {@code i} of this section before the call.
         * <p>
         * Taken nodes count as rendered: they are left in the list in front of the nodes no technique
         * took, so a technique should take exactly the nodes it renders.
         * <p>
         * If {@code filter} throws, this section keeps every node, the accepted ones first, then the
         * untested and rejected ones.
         *
         * @param filter accepts the nodes to take
         * @return section of the taken nodes, in the order they had
         */
        public Section partition(IntPredicate filter) {
            ensureScratch(length); // rejected nodes are held there until the accepted ones are moved
            int[] a = nodes;
            int end = from + length, read = from, write = from, rejected = 0;
            try {
                for (; read < end; read++) {
                    int node = a[read];
                    if (filter.test(node)) {
                        a[write++] = node;
                    } else {
                        scratch[rejected++] = node;
                    }
                }
            } finally {
                // only non-zero if filter threw
                int untested = end - read;
                System.arraycopy(a, read, a, write, untested);
                System.arraycopy(scratch, 0, a, write + untested, rejected);
            }
            Section taken = new Section(from, write - from);
            length -= write - from;
            from = write;
            return taken;
        }

        /**
         * Takes the leading nodes for which a predicate holds.
         *
         * @param func predicate tested on node ids
         * @return section of the nodes taken
         */
        public Section takeWhile(IntPredicate func) {
            int split = 0;
            while (func.test(nodes[from + split])) {
                split++;
            }
            Section s = new Section(from, split);
            from += split;
            length -= split;
            return s;
        }

        /**
         * Takes a number of leading nodes.
         *
         * @param nodes number of nodes to take
         * @return section of the nodes taken
         */
        public Section take(int nodes) {
            Section s = new Section(from, nodes);
            from += nodes;
            length -= nodes;
            return s;
        }

        /**
         * Creates a section of part of this section, without taking its nodes.
         *
         * @param fromIndex first index, inclusive
         * @param toIndex last index, exclusive
         * @return section
         * @throws IndexOutOfBoundsException if the range is out of bounds
         */
        public Section section(int fromIndex, int toIndex) {
            if (fromIndex < 0 || fromIndex > toIndex || toIndex > length) {
                throw new IndexOutOfBoundsException();
            }
            return new Section(from + fromIndex, toIndex - fromIndex);
        }

    }

}
