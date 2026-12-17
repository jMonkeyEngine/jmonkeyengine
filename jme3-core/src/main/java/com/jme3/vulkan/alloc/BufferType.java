package com.jme3.vulkan.alloc;

public enum BufferType {

    /**
     * Memory is device-local and unaccessible by the host.
     * Typically has very fast device access.
     */
    Local,

    /**
     * Primary memory is device-local, but a streaming buffer
     * is maintained to occassionally upload changes to primary
     * memory.
     */
    Dynamic,

    /**
     * Similar to {@link #Dynamic}, except the transfer is optimized
     * to copy from device to host.
     */
    Readback,

    /**
     * Memory is accessible from both the host and device. Good when
     * the buffer frequently changes, but has suboptimal device read/write
     * times.
     */
    Streaming,

    /**
     * Temporary memory designed to be reclaimed. Good for one-off data
     * transfers between the host and device local memory.
     */
    Staging

}
