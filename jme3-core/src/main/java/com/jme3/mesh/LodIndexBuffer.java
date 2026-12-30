package com.jme3.mesh;

import com.jme3.buffer.GpuBuffer;

/**
 * An {@link IdxBuffer} with one or more LODs, each a range of indices in the same buffer.
 * <p>
 * The ranges may be in any order, and may overlap, e.g. if a less detailed LOD reuses the end
 * of a more detailed one. If there is more than one LOD, none may be empty, so no LOD can be
 * skipped.
 */
public class LodIndexBuffer implements IdxBuffer {

    private final IndexType type;
    private final GpuBuffer buffer;
    private final int[] firstIndices;
    private final int[] indexCounts;

    /**
     * Creates an index buffer holding several LODs.
     *
     * @param type type each index is packed as
     * @param buffer buffer holding the indices of every LOD
     * @param firstIndices first index of each LOD, counted in indices from the start of
     *                     {@code buffer}, from the most detailed LOD to the least
     * @param indexCounts number of indices of each LOD, in the same order
     * @throws IllegalArgumentException if there are no LODs, the arrays differ in length, a
     *                                  LOD does not fit in {@code buffer}, or there is more
     *                                  than one LOD and one of them is empty
     */
    public LodIndexBuffer(IndexType type, GpuBuffer buffer, int[] firstIndices, int[] indexCounts) {
        if (firstIndices.length == 0) {
            throw new IllegalArgumentException("An index buffer needs at least one LOD.");
        }
        if (firstIndices.length != indexCounts.length) {
            throw new IllegalArgumentException("Got " + firstIndices.length + " first indices for "
                    + indexCounts.length + " index counts.");
        }
        int capacity = buffer.capacity() / type.getBytes();
        for (int i = 0; i < firstIndices.length; i++) {
            if (firstIndices[i] < 0 || indexCounts[i] < 0 || firstIndices[i] + indexCounts[i] > capacity) {
                throw new IllegalArgumentException("LOD " + i + " (indices " + firstIndices[i] + " to "
                        + (firstIndices[i] + indexCounts[i]) + ") does not fit in " + capacity + " indices.");
            }
            if (indexCounts[i] == 0 && firstIndices.length > 1) {
                throw new IllegalArgumentException("LOD " + i + " is empty: LODs cannot be skipped.");
            }
        }
        this.type = type;
        this.buffer = buffer;
        this.firstIndices = firstIndices.clone();
        this.indexCounts = indexCounts.clone();
    }

    @Override
    public IndexType getIndexType() {
        return type;
    }

    @Override
    public GpuBuffer getBuffer() {
        return buffer;
    }

    @Override
    public int getNumLodLevels() {
        return firstIndices.length;
    }

    @Override
    public int getFirstIndex(int lod) {
        return firstIndices[lod];
    }

    @Override
    public int getIndexCount(int lod) {
        return indexCounts[lod];
    }

    @Override
    public int get(int lod, int index) {
        if (lod >= firstIndices.length) {
            throw new IllegalArgumentException("LOD " + lod + " does not exist.");
        }
        switch (type) {
            case UInt32: return buffer.cache().getInt((firstIndices[lod] + index) * type.getBytes());
            case UInt16: return buffer.cache().getShort((firstIndices[lod] + index) * type.getBytes());
            case UInt8: return buffer.cache().getByte((firstIndices[lod] + index) * type.getBytes());
            default: throw new UnsupportedOperationException();
        }
    }

}
