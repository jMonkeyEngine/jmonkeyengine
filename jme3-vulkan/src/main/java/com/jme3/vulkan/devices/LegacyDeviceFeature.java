package com.jme3.vulkan.devices;

import com.jme3.vulkan.util.PNextChain;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures2;

/**
 * Device feature of the Vulkan 1.0 core feature struct.
 */
public interface LegacyDeviceFeature extends DeviceFeature {

    /**
     * Enables the feature.
     *
     * @param features core features to enable on the device
     */
    void enableFeature(VkPhysicalDeviceFeatures features);

    /**
     * Weighs a device by its support of the feature.
     *
     * @param features core features the device supports
     * @return weight to add, or null to reject the device
     */
    Float evaluateSupport(VkPhysicalDeviceFeatures features);

    /**
     * Tests whether a device supports the feature.
     *
     * @param features core features the device supports
     * @return true if supported
     */
    boolean isSupported(VkPhysicalDeviceFeatures features);

    @Override
    default void enableFeature(PNextChain features) {
        enableFeature(features.get(VkPhysicalDeviceFeatures2.class).features());
    }

    @Override
    default Float evaluateSupport(PNextChain features) {
        return evaluateSupport(features.get(VkPhysicalDeviceFeatures2.class).features());
    }

    @Override
    default boolean isSupported(PNextChain features) {
        return isSupported(features.get(VkPhysicalDeviceFeatures2.class).features());
    }

}
