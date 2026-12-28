package com.jme3.vulkan.commands;

import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.devices.PhysicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDeviceQueueCreateInfo;
import org.lwjgl.vulkan.VkQueueFamilyProperties;

import java.nio.IntBuffer;

/**
 * Queue families a device needs, found from its queue family properties.
 */
public interface QueueFamilies {

    /**
     * Finds the needed families.
     *
     * @param device physical device
     * @param properties queue family properties of the device
     * @return true if every needed family was found
     */
    boolean populate(PhysicalDevice device, VkQueueFamilyProperties.Buffer properties);

    /**
     * Creates the queue create infos for the needed families.
     *
     * @param stack memory stack to allocate on
     * @return queue create infos
     */
    VkDeviceQueueCreateInfo.Buffer createLogicalBuffers(MemoryStack stack);

    /**
     * Creates the queues, once the logical device is built.
     *
     * @param device logical device
     */
    void createQueues(LogicalDevice device);

    /**
     * Tests whether every needed family was found.
     *
     * @return true if complete
     */
    boolean isComplete();

    /**
     * Returns the families sharing swapchain images concurrently.
     *
     * @param stack memory stack to allocate on
     * @return family indices
     */
    IntBuffer getSwapchainConcurrentBuffers(MemoryStack stack);

}
