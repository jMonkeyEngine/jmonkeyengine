package com.jme3.buffer;

import com.jme3.commands.CommandBuffer;
import com.jme3.memory.MemoryProp;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.Flag;

/**
 * Buffer of memory on the device, accessed through a host-side {@link DataBuffer cache}.
 *
 * <p>Writes go to the cache and reach the device when the cache is {@link #flushCache flushed};
 * reads come from the cache after it is {@link #invalidateCache invalidated}.
 */
public interface GpuBuffer extends Destructable {

    /**
     * Ways a buffer is used.
     */
    enum Role implements Flag<Role> {

        /** Uniform buffer. */
        Uniform,
        /** Index buffer. */
        Index,
        /** Storage buffer. */
        Storage,
        /** Storage texel buffer. */
        StorageTexel,
        /** Source of indirect command parameters. */
        Indirect,
        /** Destination of transfers. */
        TransferDst,
        /** Source of transfers. */
        TransferSrc,
        /** Uniform texel buffer. */
        UniformTexel,
        /** Vertex buffer. */
        Vertex,
        /**
         * No use.
         */
        None(0);

        private final int bits;

        Role() {
            this.bits = 1 << ordinal();
        }

        Role(int bits) {
            this.bits = bits;
        }

        @Override
        public int bits() {
            return bits;
        }

    }

    /**
     * Returns the host-side cache of this buffer.
     *
     * @return cache
     */
    DataBuffer cache();

    /**
     * Flushes this buffer's cache to the device.
     *
     * @param cmd command buffer to record any transfer to
     */
    void flushCache(CommandBuffer cmd);

    /**
     * Invalidates this buffer's cache so that it is refreshed from the device.
     *
     * @param cmd command buffer to record any transfer to
     */
    void invalidateCache(CommandBuffer cmd);

    /**
     * Gets the capacity in bytes of this buffer.
     *
     * @return capacity in bytes
     */
    int capacity();

    /**
     * Offset of the region described by this buffer object relative
     * to the actual buffer start.
     *
     * @return offset in bytes
     */
    int offset();

    /**
     * Gets the graphics API handle of this buffer.
     *
     * @return graphics API handle
     */
    long getHandle();

    /**
     * Gets the abilities of this buffer. This buffer may only perform tasks allowed
     * by its abilities.
     *
     * @return buffer abilities
     */
    Flag<Role> getRoles();

    /**
     * Gets properties of the memory backing this buffer.
     *
     * @return memory properties
     */
    Flag<MemoryProp> getMemoryProperties();

    /**
     * Returns true if the memory backing this buffer is accessible by the host.
     *
     * @return true if host accessible
     */
    default boolean isHostAccessible() {
        return getMemoryProperties().contains(MemoryProp.HostVisible);
    }

}
