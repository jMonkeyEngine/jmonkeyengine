package com.jme3.vulkan.commands;

import com.jme3.sync.Fence;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Queue of a {@link LogicalDevice}, which command buffers are submitted to. Every use of the queue
 * is synchronized on it, as Vulkan requires.
 */
public class CommandQueue {

    private final LogicalDevice<?> device;
    private final VkQueue queue;
    private final int familyIndex, queueIndex;
    private final Executor executor = Executors.newCachedThreadPool();

    /**
     * Gets a queue of a device.
     *
     * @param device logical device
     * @param familyIndex queue family index
     * @param queueIndex queue index within the family
     */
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

    /**
     * Submits to this queue without a fence.
     *
     * @param info submit infos
     */
    public void submit(VkSubmitInfo.Buffer info) {
        submit(info, null);
    }

    /**
     * Submits to this queue. Synchronized, as Vulkan requires of every use of a queue, so
     * threads such as asset loaders can submit while the render thread does.
     *
     * @param info submit infos
     * @param fence fence to signal once the submissions complete, or null
     */
    public synchronized void submit(VkSubmitInfo.Buffer info, Fence fence) {
        check(vkQueueSubmit(queue, info, fence != null ? fence.getId() : VK_NULL_HANDLE),
                "Failed to submit to queue.");
    }

    /**
     * Waits until the queue is idle.
     */
    public synchronized void waitIdle() {
        vkQueueWaitIdle(queue);
    }

    /**
     * Returns the device of the queue.
     *
     * @return logical device
     */
    public LogicalDevice<?> getDevice() {
        return device;
    }

    /**
     * Returns the Vulkan queue.
     *
     * @return queue
     */
    public VkQueue getQueue() {
        return queue;
    }

    /**
     * Returns the queue family index.
     *
     * @return family index
     */
    public int getFamilyIndex() {
        return familyIndex;
    }

    /**
     * Returns the queue index within its family.
     *
     * @return queue index
     */
    public int getQueueIndex() {
        return queueIndex;
    }

    /**
     * Returns an executor for work related to the queue, backed by a cached thread pool.
     *
     * @return executor
     */
    public Executor getAsyncExecutor() {
        return executor;
    }

}
