package com.jme3.vulkan.commands;

import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.util.Flag;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkDevice;

import java.nio.LongBuffer;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Vulkan {@link CommandPool} of command buffers submitted to one {@link CommandQueue}. The pool lives until it or its
 * device is destroyed; destroying the pool frees every command buffer allocated from it.
 */
public class VulkanCommandPool implements CommandPool {

    private final CommandQueue queue;
    private final Flag<Create> flags;
    private final Lock allocLock = new ReentrantLock();
    private final long handle;
    private final ResourceLifecycle lifecycle;

    /**
     * Creates a pool whose command buffers can be reset individually.
     *
     * @param queue queue the command buffers are submitted to
     */
    public VulkanCommandPool(CommandQueue queue) {
        this(queue, Create.ResetCommandBuffer);
    }

    /**
     * Creates a pool.
     *
     * @param queue queue the command buffers are submitted to
     * @param flags creation flags
     */
    public VulkanCommandPool(CommandQueue queue, Flag<Create> flags) {
        this.queue = queue;
        this.flags = flags;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandPoolCreateInfo create = VkCommandPoolCreateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO)
                    .flags(VulkanEnums.instance.getCommandPoolCreateFlag(this.flags))
                    .queueFamilyIndex(queue.getFamilyIndex());
            LongBuffer idBuf = stack.mallocLong(1);
            check(vkCreateCommandPool(queue.getDevice().getHandle(), create, null, idBuf),
                    "Failed to create command pool.");
            handle = idBuf.get(0);
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        VkDevice device = queue.getDevice().getHandle();
        long handle = this.handle;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroyCommandPool(device, handle, null));
        queue.getDevice().getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * @return {@code VkCommandPool} handle
     */
    @Override
    public long getHandle() {
        return handle;
    }

    /**
     * Allocates {@code n} command buffers from this pool.
     *
     * @param level level of the allocated buffers
     * @param n number of buffers to allocate
     * @return allocated buffers
     */
    @Override
    public CommandBuffer[] allocate(CommandBuffer.Level level, int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("Must allocate at least one command buffer.");
        }
        CommandBuffer[] buffers = new CommandBuffer[n];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferAllocateInfo allocate = VkCommandBufferAllocateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO)
                    .commandPool(handle)
                    .level(level.getEnum(VulkanEnums.instance))
                    .commandBufferCount(buffers.length);
            PointerBuffer ptrs = stack.mallocPointer(buffers.length);
            VkDevice device = queue.getDevice().getHandle();
            allocLock.lock();
            try {
                check(vkAllocateCommandBuffers(device, allocate, ptrs),
                        "Failed to allocate command buffers");
            } finally {
                allocLock.unlock();
            }
            for (int i = 0; i < buffers.length; i++) {
                buffers[i] = new VulkanCommandBuffer(this, new VkCommandBuffer(ptrs.get(), device));
            }
        }
        return buffers;
    }

    /**
     * Resets this pool and all command buffers allocated by this pool.
     * This is a more performant alternative to {@link CommandBuffer#reset() individually resetting}
     * each command buffer.
     *
     * @param releaseResources true to release resources consumed by this pool back to the system
     */
    @Override
    public void reset(boolean releaseResources) {
        vkResetCommandPool(queue.getDevice().getHandle(), handle, VulkanEnums.instance.getCommandPoolResetFlag(Flag.<Reset>empty().addIf(releaseResources, Reset.ReleaseResources)));
    }

    /**
     * Returns the device of the pool.
     *
     * @return logical device
     */
    public LogicalDevice<?> getDevice() {
        return queue.getDevice();
    }

    /**
     * Returns the queue the command buffers are submitted to.
     *
     * @return command queue
     */
    public CommandQueue getQueue() {
        return queue;
    }

    @Override
    public Flag<Create> getFlags() {
        return flags;
    }

}
