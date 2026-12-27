package com.jme3.memory;

import com.jme3.util.Flag;

public enum MemoryProp implements Flag<MemoryProp> {

    DeviceLocal,
    HostVisible,
    HostCoherent,
    HostCached;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
