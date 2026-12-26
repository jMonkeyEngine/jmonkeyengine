package com.jme3.vulkan.commands;

import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK14.*;

public class CommandQueue {

    private final LogicalDevice<?> device;
    private final VkQueue queue;
    private final int familyIndex, queueIndex;
    private final Executor executor = Executors.newCachedThreadPool();

    public CommandQueue(LogicalDevice<?> device, int familyIndex, int queueIndex) {
        this.device = device;
        this.familyIndex = familyIndex;
        this.queueIndex = queueIndex;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer ptr = stack.mallocPointer(1);
            vkGetDeviceQueue(device.getHandle(), familyIndex, queueIndex, ptr);
            queue = new VkQueue(ptr.get(0), device.getHandle());
        }
    }

    public void submit(VkSubmitInfo.Buffer info) {
        submit(info, null);
    }

    /**
     * Submits to this queue. Synchronized, as Vulkan requires of every use of a queue, so
     * threads such as asset loaders can submit while the render thread does.
     */
    public synchronized void submit(VkSubmitInfo.Buffer info, Fence fence) {
        check(vkQueueSubmit(queue, info, fence != null ? fence.getId() : VK_NULL_HANDLE),
                "Failed to submit to queue.");
    }

    public synchronized void waitIdle() {
        vkQueueWaitIdle(queue);
    }

    public LogicalDevice<?> getDevice() {
        return device;
    }

    public VkQueue getQueue() {
        return queue;
    }

    public int getFamilyIndex() {
        return familyIndex;
    }

    public int getQueueIndex() {
        return queueIndex;
    }

    public Executor getAsyncExecutor() {
        return executor;
    }

}
