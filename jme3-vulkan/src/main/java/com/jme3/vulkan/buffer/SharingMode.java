package com.jme3.vulkan.buffer;

import com.jme3.util.IntEnum;

import static org.lwjgl.vulkan.VK10.*;

/**
 * How buffers and images are shared between queue families.
 */
public enum SharingMode implements IntEnum<SharingMode> {

    /**
     * Owned by one queue family at a time; ownership must be transferred.
     */
    Exclusive(VK_SHARING_MODE_EXCLUSIVE),
    /**
     * Used by several queue families concurrently.
     */
    Concurrent(VK_SHARING_MODE_CONCURRENT);

    private final int vk;

    SharingMode(int vk) {
        this.vk = vk;
    }

    @Override
    public int getEnum() {
        return vk;
    }

}
