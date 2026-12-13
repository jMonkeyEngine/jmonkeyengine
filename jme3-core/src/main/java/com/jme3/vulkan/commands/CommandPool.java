package com.jme3.vulkan.commands;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkDevice;

import java.nio.LongBuffer;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Pool of command buffers submitted to one {@link CommandQueue}. The pool lives until it or its
 * device is destroyed; destroying the pool frees every command buffer allocated from it.
 */
public class CommandPool implements Destructable {

    public enum Create implements Flag<Create> {

        Transient(VK_COMMAND_POOL_CREATE_TRANSIENT_BIT),
        ResetCommandBuffer(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT),
        Protected(VK_COMMAND_POOL_CREATE_PROTECTED_BIT);

        private final int vkEnum;

        Create(int vkEnum) {
            this.vkEnum = vkEnum;
        }

        @Override
        public int bits() {
            return vkEnum;
        }

    }

    public enum Reset implements Flag<Reset> {

        ReleaseResources(VK_COMMAND_POOL_RESET_RELEASE_RESOURCES_BIT);

        private final int bits;

        Reset(int bits) {
            this.bits = bits;
        }

        @Override
        public int bits() {
            return bits;
        }
    }

    private final CommandQueue queue;
    private final Flag<Create> flags;
    private final Lock allocLock = new ReentrantLock();
    /**
     * Wraps each allocated {@code VkCommandBuffer} handle. Owned by the pool so that
     * callers cannot dictate which {@link CommandBuffer} implementation they receive.
     */
    private final BiFunction<CommandPool, VkCommandBuffer, ? extends CommandBuffer> factory = VulkanCommandBuffer::new;
    /**
     * {@code VkCommandPool} handle.
     */
    private final long object;
    private final ResourceLifecycle lifecycle;

    public CommandPool(CommandQueue queue) {
        this(queue, Create.ResetCommandBuffer);
    }

    public CommandPool(CommandQueue queue, Flag<Create> flags) {
        this.queue = queue;
        this.flags = flags;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandPoolCreateInfo create = VkCommandPoolCreateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO)
                    .flags(this.flags.bits())
                    .queueFamilyIndex(queue.getFamilyIndex());
            LongBuffer idBuf = stack.mallocLong(1);
            check(vkCreateCommandPool(queue.getDevice().getHandle(), create, null, idBuf),
                    "Failed to create command pool.");
            object = idBuf.get(0);
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        VkDevice device = queue.getDevice().getHandle();
        long handle = object;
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
    public long getHandle() {
        return object;
    }

    /**
     * Allocates {@code n} command buffers from this pool.
     *
     * @param level level of the allocated buffers
     * @param n number of buffers to allocate
     * @return allocated buffers
     */
    public CommandBuffer[] allocate(CommandBuffer.Level level, int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("Must allocate at least one command buffer.");
        }
        CommandBuffer[] buffers = new CommandBuffer[n];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferAllocateInfo allocate = VkCommandBufferAllocateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO)
                    .commandPool(object)
                    .level(level.getEnum())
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
                buffers[i] = factory.apply(this, new VkCommandBuffer(ptrs.get(), device));
            }
        }
        return buffers;
    }

    /**
     * Allocates a command buffer from this pool.
     *
     * @param level level of the allocated buffer
     * @return allocated buffer
     * @see #allocate(CommandBuffer.Level, int)
     */
    public CommandBuffer allocate(CommandBuffer.Level level) {
        return allocate(level, 1)[0];
    }

    /**
     * Resets this pool and all command buffers allocated by this pool.
     * This is a more performant alternative to {@link CommandBuffer#reset() individually resetting}
     * each command buffer.
     *
     * @param releaseResources true to release resources consumed by this pool back to the system
     */
    public void reset(boolean releaseResources) {
        vkResetCommandPool(queue.getDevice().getHandle(), object, Flag.empty().addIf(releaseResources, Reset.ReleaseResources).bits());
    }

    public CommandBuffer immediate(Consumer<CommandBuffer> commands) {
        CommandBuffer cmd = allocate(CommandBuffer.Level.Primary);
        cmd.beginRecording();
        commands.accept(cmd);
        cmd.endRecording();
        cmd.submit();
        return cmd;
    }

    public LogicalDevice<?> getDevice() {
        return queue.getDevice();
    }

    public CommandQueue getQueue() {
        return queue;
    }

    public Flag<Create> getFlags() {
        return flags;
    }

}
