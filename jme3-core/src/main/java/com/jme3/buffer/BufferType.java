package com.jme3.buffer;

/**
 * How a buffer's memory is placed and kept in sync between host and device.
 */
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
    Streaming

}
