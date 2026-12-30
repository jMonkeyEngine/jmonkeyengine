package com.jme3.vulkan.devices;

import org.lwjgl.vulkan.VkPhysicalDeviceProperties;

/**
 * Weighs physical devices by their properties, or rejects them.
 */
public interface DeviceProperty {

    /**
     * Weighs a device by its properties.
     *
     * @param properties device properties
     * @return weight to add, or null to reject the device
     */
    Float evaluateDeviceProperties(VkPhysicalDeviceProperties properties);

    /**
     * Rejects devices whose largest sampler anisotropy is below a threshold.
     *
     * @param threshold required anisotropy
     * @return device property
     */
    static DeviceProperty maxAnisotropy(float threshold) {
        return p -> p.limits().maxSamplerAnisotropy() >= threshold ? 0f : null;
    }

}
