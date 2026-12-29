package com.jme3.mesh;

import com.jme3.buffer.GpuBuffer;

/**
 * Index data in a {@link GpuBuffer}, packed as an {@link IndexType}, divided into one or more
 * levels of detail (LODs).
 * <p>
 * Each LOD is a range of indices in the same buffer, so switching LOD only changes which range
 * a draw reads. LOD 0 is the most detailed, and is what is drawn and read when no LOD is
 * specified.
 * <p>
 * LODs are numbered from 0 with none skipped: implementations with more than one LOD must
 * give every LOD at least one index, so any LOD a selector picks draws something. A buffer
 * with a single LOD may be empty, e.g. for a mesh with nothing to draw.
 *
 * @see BasicIndexBuffer
 * @see LodIndexBuffer
 */
public interface IdxBuffer {

    /**
     * Reads an index of a LOD.
     *
     * @param lod LOD level
     * @param index position within the LOD
     * @return the vertex index
     */
    int get(int lod, int index);

    /**
     * Gets the type each index in {@link #getBuffer()} is packed as.
     *
     * @return index type
     */
    IndexType getIndexType();

    /**
     * Gets the buffer holding the indices of every LOD.
     *
     * @return backing buffer
     */
    GpuBuffer getBuffer();

    /**
     * Gets the number of LODs, which is at least one.
     *
     * @return number of LODs
     */
    int getNumLodLevels();

    /**
     * Gets the index, counted in indices from the start of {@link #getBuffer()}, of the first
     * index of {@code lod}.
     *
     * @param lod LOD, from 0 to {@link #getNumLodLevels()} minus one
     * @return first index of the LOD
     * @throws IndexOutOfBoundsException if {@code lod} is not a LOD of this buffer
     */
    int getFirstIndex(int lod);

    /**
     * Gets the number of indices of {@code lod}.
     *
     * @param lod LOD, from 0 to {@link #getNumLodLevels()} minus one
     * @return index count of the LOD
     * @throws IndexOutOfBoundsException if {@code lod} is not a LOD of this buffer
     */
    int getIndexCount(int lod);

    /**
     * Gets the number of indices of LOD 0.
     *
     * @return index count of LOD 0
     */
    default int getIndexCount() {
        return getIndexCount(0);
    }

}
