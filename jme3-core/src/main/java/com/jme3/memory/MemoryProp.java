package com.jme3.memory;

import com.jme3.util.Flag;

/**
 * Properties of device memory.
 */
public enum MemoryProp implements Flag<MemoryProp> {

    /** Fastest for the device to access. */
    DeviceLocal,
    /** Mappable by the host. */
    HostVisible,
    /** Host writes are visible to the device without flushing. */
    HostCoherent,
    /** Cached on the host. */
    HostCached;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
