package com.jme3.mesh;

import com.jme3.buffer.GpuBuffer;

/**
 * An {@link IdxBuffer} with a single LOD, which is every index the buffer has room for.
 */
public class BasicIndexBuffer implements IdxBuffer {

    private final IndexType type;
    private final GpuBuffer buffer;

    /**
     * Creates an index buffer with a single LOD covering the whole buffer.
     *
     * @param type type each index is packed as
     * @param buffer buffer holding the indices
     */
    public BasicIndexBuffer(IndexType type, GpuBuffer buffer) {
        this.type = type;
        this.buffer = buffer;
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
        return 1;
    }

    @Override
    public int getFirstIndex(int lod) {
        checkLod(lod);
        return 0;
    }

    /**
     * Gets how many indices {@link #getBuffer()} has room for, derived from its byte
     * capacity and {@link #getIndexType()}.
     *
     * @param lod must be 0
     * @return index count
     */
    @Override
    public int getIndexCount(int lod) {
        checkLod(lod);
        return buffer.capacity() / type.getBytes();
    }

    @Override
    public int get(int lod, int index) {
        checkLod(lod);
        switch (type) {
            case UInt32: return buffer.cache().getInt(index * type.getBytes());
            case UInt16: return buffer.cache().getShort(index * type.getBytes());
            case UInt8: return buffer.cache().getByte(index * type.getBytes());
            default: throw new UnsupportedOperationException();
        }
    }

    private static void checkLod(int lod) {
        if (lod != 0) {
            throw new IndexOutOfBoundsException("LOD " + lod + " out of bounds for 1 LOD.");
        }
    }

}
