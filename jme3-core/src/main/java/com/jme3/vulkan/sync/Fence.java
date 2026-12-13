package com.jme3.vulkan.sync;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkFenceCreateInfo;

import java.util.concurrent.TimeUnit;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.*;

public class Fence implements Destructable {

    private final LogicalDevice<?> device;
    private final long object;
    private ResourceLifecycle lifecycle;

    public Fence(LogicalDevice<?> device) {
        this(device, false);
    }

    public Fence(LogicalDevice<?> device, boolean signal) {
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

    public void block(long timeoutMillis) {
        check(vkWaitForFences(device.getHandle(), object, true, TimeUnit.MILLISECONDS.toNanos(timeoutMillis)),
                "Fence wait expired.");
    }

    public void blockThenReset(long timeoutMillis) {
        block(timeoutMillis);
        reset();
    }

    public void reset() {
        vkResetFences(device.getHandle(), object);
    }

    public boolean isBlocking() {
        return vkGetFenceStatus(device.getHandle(), object) != VK_SUCCESS;
    }

    public long getId() {
        return object;
    }

}
