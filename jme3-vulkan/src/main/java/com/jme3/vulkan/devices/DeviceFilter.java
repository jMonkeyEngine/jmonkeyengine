package com.jme3.vulkan.devices;

import com.jme3.vulkan.window.surface.Surface;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkExtensionProperties;

import java.util.Arrays;
import java.util.Collection;

/**
 * Weighs physical devices for a {@link LogicalDevice}, or rejects them.
 */
public interface DeviceFilter {

    /**
     * Weighs a device.
     *
     * @param device physical device
     * @return weight to add, or null to reject the device
     */
    Float evaluateDevice(PhysicalDevice device);

    /**
     * Rejects devices missing any of some extensions.
     *
     * @param exts extension names
     * @return filter
     */
    static DeviceExtensionSupport extensions(String... exts) {
        return new DeviceExtensionSupport(Arrays.asList(exts));
    }

    /**
     * Rejects devices missing any of some extensions.
     *
     * @param exts extension names
     * @return filter
     */
    static DeviceExtensionSupport extensions(Collection<String> exts) {
        return new DeviceExtensionSupport(exts);
    }

    /**
     * Rejects devices that cannot present to a surface.
     *
     * @param surface surface to present to
     * @return filter
     */
    static DeviceSwapchainSupport swapchain(Surface surface) {
        return new DeviceSwapchainSupport(surface);
    }

    /**
     * Rejects devices missing any of some extensions.
     */
    class DeviceExtensionSupport implements DeviceFilter {

        private final Collection<String> extensions;

        /**
         * Creates a filter.
         *
         * @param extensions required extension names
         */
        public DeviceExtensionSupport(Collection<String> extensions) {
            this.extensions = extensions;
        }

        @Override
        public Float evaluateDevice(PhysicalDevice device) {
            VkExtensionProperties.Buffer exts = device.getExtensionProperties();
            if (extensions.stream().allMatch(e -> exts.stream().anyMatch(p -> p.extensionNameString().equals(e)))) {
                return 0f;
            }
            return null;
        }

    }

    /**
     * Rejects devices that cannot present to a surface.
     */
    class DeviceSwapchainSupport implements DeviceFilter {

        private final Surface surface;

        /**
         * Creates a filter.
         *
         * @param surface surface to present to
         */
        public DeviceSwapchainSupport(Surface surface) {
            this.surface = surface;
        }

        @Override
        public Float evaluateDevice(PhysicalDevice device) {
            if (device.querySwapchainSupport(surface)) {
                return 0f;
            }
            return null;
        }

    }

}
