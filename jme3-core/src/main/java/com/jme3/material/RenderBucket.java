package com.jme3.material;

import java.util.Arrays;

/**
 * The nodes a technique renders with equal {@link RenderKey render keys}, which can be drawn
 * together, in the order they were given.
 * <p>
 * Buckets are reused from frame to frame by the technique that fills them, so they are only valid
 * during the {@link AbstractShadingTechnique#renderBuckets} call they are given to.
 */
public final class RenderBucket {

    private RenderKey key;
    private int[] nodes = new int[8];
    private int size = 0;

    RenderBucket() {}

    /**
     * Empties the bucket and sets its key.
     *
     * @param key key of the nodes to add
     */
    public void reset(RenderKey key) {
        this.key = key;
        size = 0;
    }

    /**
     * Adds a node.
     *
     * @param node node id
     */
    public void add(int node) {
        if (size == nodes.length) {
            nodes = Arrays.copyOf(nodes, size * 2);
        }
        nodes[size++] = node;
    }

    /**
     * Returns the key.
     *
     * @return key every node of this bucket is drawn with
     */
    public RenderKey getKey() {
        return key;
    }

    /**
     * Returns the number of nodes.
     *
     * @return number of nodes in this bucket
     */
    public int size() {
        return size;
    }

    /**
     * Returns a node.
     *
     * @param index index of the node, less than {@link #size()}
     * @return node id
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public int get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for " + size + " nodes.");
        }
        return nodes[index];
    }

}
