package com.jme3.vulkan.buffer;

/**
 * The region of a buffer a {@link BufferDescription} is bound to.
 */
public class BufferBindingInfo {

    private GpuBuffer buffer;
    private int offset, limit;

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

    public void unbind() {
        buffer = null;
    }

    public GpuBuffer getBuffer() {
        return buffer;
    }

    public void setBuffer(GpuBuffer buffer) {
        this.buffer = buffer;
    }

    public int getOffset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    public int getLimit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }

    public int getSize() {
        return limit - offset;
    }

    public boolean isBound() {
        return buffer != null;
    }

}
