package com.jme3.descriptors;

import java.util.Objects;

/**
 * Snapshot of a buffer region bound to a buffer descriptor.
 */
public final class BufferArtifact {

    private final long handle, offset, range;

    /**
     * Creates an artifact.
     *
     * @param handle native buffer handle
     * @param offset byte offset of the region
     * @param range byte size of the region
     */
    public BufferArtifact(long handle, long offset, long range) {
        this.handle = handle;
        this.offset = offset;
        this.range = range;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        BufferArtifact that = (BufferArtifact) o;
        return handle == that.handle && offset == that.offset && range == that.range;
    }

    @Override
    public int hashCode() {
        return Objects.hash(handle, offset, range);
    }

    /**
     * Returns the handle.
     *
     * @return handle
     */
    public long getHandle() {
        return handle;
    }

    /**
     * Returns the offset.
     *
     * @return offset
     */
    public long getOffset() {
        return offset;
    }

    /**
     * Returns the range.
     *
     * @return range
     */
    public long getRange() {
        return range;
    }

}
