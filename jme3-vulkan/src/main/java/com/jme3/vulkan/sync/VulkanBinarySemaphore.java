package com.jme3.vulkan.sync;

import com.jme3.sync.BinarySemaphore;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link BinarySemaphore}, destroyed along with its device.
 */
public class VulkanBinarySemaphore implements BinarySemaphore {

    private final LogicalDevice<?> device;
    private final long handle;
    private final ResourceLifecycle lifecycle;

    /**
     * Creates a semaphore.
     *
     * @param device logical device
     */
    public VulkanBinarySemaphore(LogicalDevice<?> device) {
        this.device = device;
        VkDevice vkDevice = device.getHandle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // semaphores are binary by default, which works without Vulkan 1.2
            VkSemaphoreCreateInfo create = VkSemaphoreCreateInfo.calloc(stack).sType$Default();
            handle = getLong(stack, ptr -> check(vkCreateSemaphore(vkDevice, create, null, ptr),
                    "Failed to create semaphore."));
        }
        long h = handle;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroySemaphore(vkDevice, h, null));
        device.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    @Override
    public long getSemaphoreObject() {
        return handle;
    }

    @Override
    public long getTargetPayload() {
        return 0;
    }

    /**
     * Returns the device of the semaphore.
     *
     * @return logical device
     */
    public LogicalDevice<?> getDevice() {
        return device;
    }

}
