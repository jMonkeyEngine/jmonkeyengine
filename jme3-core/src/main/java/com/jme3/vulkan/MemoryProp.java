package com.jme3.vulkan;

import com.jme3.vulkan.util.Flag;

import static org.lwjgl.vulkan.VK10.*;

public enum MemoryProp implements Flag<MemoryProp> {

    DeviceLocal(VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT),
    HostVisible(VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT),
    HostCoherent(VK_MEMORY_PROPERTY_HOST_COHERENT_BIT),
    HostCached(VK_MEMORY_PROPERTY_HOST_CACHED_BIT),
    HostVisibleAndCoherent(VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT),
    HostCoherentAndCached(VK_MEMORY_PROPERTY_HOST_COHERENT_BIT | VK_MEMORY_PROPERTY_HOST_CACHED_BIT);

    private final int bits;

    MemoryProp(int bits) {
        this.bits = bits;
    }

    @Override
    public int bits() {
        return bits;
    }

}
