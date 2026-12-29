package com.jme3.buffer;

/**
 * Typed view of a range of a {@link GpuBuffer}, bound to a buffer at an offset.
 */
public interface BufferDescription {

    /**
     * Binds this description to {@code buffer} so that subsequent operations
     * interact with {@code buffer}. Any previous binding will be broken.
     *
     * @param buffer buffer to bind to (not null)
     * @param offset offset in bytes
     */
    void bind(GpuBuffer buffer, int offset);

    /**
     * Binds this description to the start of a buffer.
     *
     * @param buffer buffer to bind to
     */
    default void bind(GpuBuffer buffer) {
        bind(buffer, 0);
    }

    /**
     * Breaks any current buffer binding and does not replace it.
     */
    void unbind();

    /**
     * Retrieves the cache of the buffer this description is bound to with
     * {@link DataBuffer#position() position} set to this description's byte offset
     * from the start of {@code buffer} and {@link DataBuffer#limit() limit} set
     * to {@link DataBuffer#position()} plus this description's byte size.
     * <p>
     * The cache is not a slice: it is the bound buffer's own cache, shared with everything else
     * bound to the buffer, and only its position and limit are moved. Descriptions therefore read
     * and write it with relative operations, or absolute ones offset from its position, and
     * callers must not rely on the position and limit surviving another description's access.
     *
     * @return cache buffer
     */
    DataBuffer cache();

    /**
     * Gets the buffer this description is currently bound to.
     *
     * @return bound buffer, or null if not bound
     */
    GpuBuffer getBuffer();

    /**
     * Gets the byte offset of this description from the start of the buffer it is
     * bound to.
     *
     * @return offset in bytes
     */
    int offset();

    /**
     * Returns the offset of this description from the start of the buffer's memory, including the
     * buffer's own offset.
     *
     * @return offset in bytes
     */
    default int absoluteOffset() {
        return offset() + getBuffer().offset();
    }

    /**
     * Gets the number of bytes described by this buffer description.
     *
     * @return size in bytes
     */
    int size();

}
