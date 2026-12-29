package com.jme3.vulkan.sync;

import com.jme3.sync.Fence;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkFenceCreateInfo;

import java.util.concurrent.TimeUnit;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link Fence}, destroyed along with its device.
 */
public class VulkanFence implements Fence {

    private final LogicalDevice<?> device;
    private final long object;
    private ResourceLifecycle lifecycle;

    /**
     * Creates an unsignaled fence.
     *
     * @param device logical device
     */
    public VulkanFence(LogicalDevice<?> device) {
        this(device, false);
    }

    /**
     * Creates a fence.
     *
     * @param device logical device
     * @param signal true to create the fence signaled
     */
    public VulkanFence(LogicalDevice<?> device, boolean signal) {
        this.device = device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFenceCreateInfo create = VkFenceCreateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_FENCE_CREATE_INFO)
                    .flags(signal ? VK_FENCE_CREATE_SIGNALED_BIT : 0);
            object = getLong(stack, ptr -> check(vkCreateFence(device.getHandle(), create, null, ptr),
                    "Failed to create fence."));
            lifecycle = new ResourceLifecycle(this, () -> vkDestroyFence(device.getHandle(), nonNull(object), null));
            device.getLifecycle().addDependent(lifecycle);
        }
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    public String toString() {
        return "Fence[" + !isBlocking() + "]";
    }

    @Override
    public void block(long timeoutMillis) {
        check(vkWaitForFences(device.getHandle(), object, true, TimeUnit.MILLISECONDS.toNanos(timeoutMillis)),
                "Fence wait expired.");
    }

    @Override
    public void reset() {
        vkResetFences(device.getHandle(), object);
    }

    @Override
    public boolean isBlocking() {
        return vkGetFenceStatus(device.getHandle(), object) != VK_SUCCESS;
    }

    @Override
    public long getId() {
        return object;
    }

}
