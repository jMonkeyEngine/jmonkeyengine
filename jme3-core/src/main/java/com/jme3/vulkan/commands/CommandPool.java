package com.jme3.vulkan.commands;

import com.jme3.util.destruction.Destructable;
import com.jme3.vulkan.util.Flag;

import java.util.function.Consumer;

import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.vulkan.VK11.VK_COMMAND_POOL_CREATE_PROTECTED_BIT;

/**
 * Pool of command buffers submitted to one device queue. Created by a graphics backend through
 * {@link com.jme3.backend.Engine#createCommandPool(com.jme3.backend.Engine.Queue, Flag)}. The pool
 * lives until it or its engine is destroyed; destroying the pool frees every command buffer
 * allocated from it.
 *
 * @see VulkanCommandPool
 */
public interface CommandPool extends Destructable {

    enum Create implements Flag<Create> {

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

    enum Reset implements Flag<Reset> {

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

    /**
     * @return native pool handle
     */
    long getHandle();

    /**
     * Allocates {@code n} command buffers from this pool.
     *
     * @param level level of the allocated buffers
     * @param n number of buffers to allocate
     * @return allocated buffers
     * @throws IllegalArgumentException if {@code n} is not positive
     */
    CommandBuffer[] allocate(CommandBuffer.Level level, int n);

    /**
     * Allocates a command buffer from this pool.
     *
     * @param level level of the allocated buffer
     * @return allocated buffer
     * @see #allocate(CommandBuffer.Level, int)
     */
    default CommandBuffer allocate(CommandBuffer.Level level) {
        return allocate(level, 1)[0];
    }

    /**
     * Resets this pool and all command buffers allocated by this pool.
     * This is a more performant alternative to {@link CommandBuffer#reset() individually resetting}
     * each command buffer.
     *
     * @param releaseResources true to release resources consumed by this pool back to the system
     */
    void reset(boolean releaseResources);

    /**
     * Allocates a primary command buffer, records {@code commands} into it and submits it.
     *
     * @param commands records the commands
     * @return the submitted command buffer
     */
    default CommandBuffer immediate(Consumer<CommandBuffer> commands) {
        CommandBuffer cmd = allocate(CommandBuffer.Level.Primary);
        cmd.beginRecording();
        commands.accept(cmd);
        cmd.endRecording();
        cmd.submit();
        return cmd;
    }

    /**
     * @return flags this pool was created with
     */
    Flag<Create> getFlags();

}
