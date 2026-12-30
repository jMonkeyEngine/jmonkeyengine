package com.jme3.buffer;

/**
 * The region of a buffer a {@link BufferDescription} is bound to.
 */
public class BufferBindingInfo {

    private GpuBuffer buffer;
    private int offset, limit;

    /**
     * Creates a buffer binding info.
     */
    public BufferBindingInfo() {}

    /**
     * Gets the cache of the bound buffer with its position and limit set to the bound region, for
     * reading and writing it with relative operations. The cache is shared by everything bound to
     * the buffer, so its position and limit only hold until something else moves them.
     *
     * @return cache of the bound buffer
     */
    public DataBuffer cache() {
        return buffer.cache().range(offset, limit);
    }

    /**
     * Breaks the binding.
     */
    public void unbind() {
        buffer = null;
    }

    /**
     * Returns the buffer.
     *
     * @return buffer
     */
    public GpuBuffer getBuffer() {
        return buffer;
    }

    /**
     * Sets the buffer.
     *
     * @param buffer buffer
     */
    public void setBuffer(GpuBuffer buffer) {
        this.buffer = buffer;
    }

    /**
     * Returns the offset.
     *
     * @return offset
     */
    public int getOffset() {
        return offset;
    }

    /**
     * Sets the offset.
     *
     * @param offset offset
     */
    public void setOffset(int offset) {
        this.offset = offset;
    }

    /**
     * Returns the limit.
     *
     * @return limit
     */
    public int getLimit() {
        return limit;
    }

    /**
     * Sets the limit.
     *
     * @param limit limit
     */
    public void setLimit(int limit) {
        this.limit = limit;
    }

    /**
     * Returns the size of the bound region.
     *
     * @return size in bytes
     */
    public int getSize() {
        return limit - offset;
    }

    /**
     * Tests whether a buffer is bound.
     *
     * @return true if bound
     */
    public boolean isBound() {
        return buffer != null;
    }

}
