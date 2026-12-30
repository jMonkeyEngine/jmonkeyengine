package com.jme3.vulkan.devices;

import com.jme3.util.destruction.Destructable;
import com.jme3.image.FormatFeature;
import com.jme3.memory.MemoryProp;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.vulkan.window.surface.Surface;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.util.Optional;

/**
 * Vulkan physical device: a GPU a {@link LogicalDevice} can be created on. Implementations decide
 * which queue families the device needs and create its queues once the logical device is built.
 */
public interface PhysicalDevice extends Destructable {

    /**
     * Returns the physical device handle.
     *
     * @return handle of this physical device
     */
    VkPhysicalDevice getHandle();

    /**
     * Finds the queue families the device needs.
     *
     * @return true if every needed family was found
     */
    boolean populateQueueFamilyIndices();

    /**
     * Creates the queue create infos for the needed queue families.
     *
     * @param stack memory stack to allocate on
     * @return queue create infos
     */
    VkDeviceQueueCreateInfo.Buffer createQueueFamilyInfo(MemoryStack stack);

    /**
     * Creates the device's queues, once the logical device is built.
     *
     * @param device logical device created on this device
     */
    void createQueues(LogicalDevice device);

    /**
     * Returns the instance of the device.
     *
     * @return Vulkan instance
     */
    VulkanInstance getInstance();

    /**
     * Returns the properties of the device's queue families.
     *
     * @return queue family properties
     */
    VkQueueFamilyProperties.Buffer getQueueFamilyProperties();

    /**
     * Returns the device properties.
     *
     * @return device properties
     */
    VkPhysicalDeviceProperties getProperties();

    /**
     * Queries the device's core features.
     *
     * @param features struct to fill
     * @return {@code features}
     */
    VkPhysicalDeviceFeatures getFeatures(VkPhysicalDeviceFeatures features);

    /**
     * Queries the device's features, including those chained to {@code features}.
     *
     * @param features struct to fill
     * @return {@code features}
     */
    VkPhysicalDeviceFeatures2 getFeatures(VkPhysicalDeviceFeatures2 features);

    /**
     * Returns the extensions the device supports.
     *
     * @return extension properties
     */
    VkExtensionProperties.Buffer getExtensionProperties();

    /**
     * Returns the device's memory properties.
     *
     * @return memory properties
     */
    VkPhysicalDeviceMemoryProperties getMemoryProperties();

    /**
     * Finds a memory type allowed by a type mask that has the given properties.
     *
     * @param types bit mask of allowed memory type indices
     * @param flags required memory properties
     * @return memory type index
     */
    int findSupportedMemoryType(int types, Flag<MemoryProp> flags);

    /**
     * Finds the first candidate format supporting the given features with the given tiling.
     *
     * @param tiling image tiling
     * @param features required format features
     * @param candidates formats in order of preference
     * @return first supported format, or empty if none are
     */
    Optional<Format> findSupportedFormat(GpuImage.Tiling tiling, Flag<FormatFeature> features, Format... candidates);

    /**
     * Tests whether the device can present to a surface.
     *
     * @param surface surface to present to
     * @return true if presentation is supported
     */
    boolean querySwapchainSupport(Surface surface);

    /**
     * Returns the compute queue.
     *
     * @return compute queue
     */
    CommandQueue getCompute();

}
