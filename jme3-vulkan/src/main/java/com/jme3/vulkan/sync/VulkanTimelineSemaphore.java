package com.jme3.vulkan.sync;

import com.jme3.sync.Semaphore;
import com.jme3.sync.TimelineSemaphore;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreTypeCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreWaitInfo;

import java.nio.LongBuffer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK12.*;

/**
 * Vulkan {@link TimelineSemaphore}, destroyed along with its device. Requires the {@code timelineSemaphore}
 * device feature.
 *
 * <p>Using the semaphore directly waits for or signals its current target payload. To refer to
 * one particular payload after the target has moved on, use a {@link SignalEvent}.</p>
 *
 * <p>Once the semaphore is destroyed, every {@link SignalEvent} of it counts as signaled: Vulkan
 * only allows a semaphore to be destroyed after every submission signaling it has completed. This
 * lets resources whose last access was signaled by a semaphore be destroyed after it, which
 * {@link ResourceLifecycle#flush()} does in no particular order.</p>
 */
public class VulkanTimelineSemaphore implements TimelineSemaphore {

    private final LogicalDevice<?> device;
    private final long handle;
    private final ResourceLifecycle lifecycle;
    private final NativeState state = new NativeState();
    private long payload;

    /**
     * Creates a semaphore with a payload of 0.
     *
     * @param device logical device
     */
    public VulkanTimelineSemaphore(LogicalDevice<?> device) {
        this(device, 0);
    }

    /**
     * Creates a semaphore.
     *
     * @param device logical device
     * @param payload initial payload
     */
    public VulkanTimelineSemaphore(LogicalDevice<?> device, long payload) {
        this.device = device;
        this.payload = payload;
        VkDevice vkDevice = device.getHandle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSemaphoreTypeCreateInfo type = VkSemaphoreTypeCreateInfo.calloc(stack)
                    .sType$Default()
                    .semaphoreType(VK_SEMAPHORE_TYPE_TIMELINE)
                    .initialValue(payload);
            VkSemaphoreCreateInfo create = VkSemaphoreCreateInfo.calloc(stack)
                    .sType$Default()
                    .pNext(type);
            handle = getLong(stack, ptr -> check(vkCreateSemaphore(vkDevice, create, null, ptr),
                    "Failed to create timeline semaphore."));
        }
        long h = handle;
        // the destroyer must not reference this, or the leak backstop could never see it
        NativeState s = state;
        lifecycle = new ResourceLifecycle(this, () -> s.destroy(() -> vkDestroySemaphore(vkDevice, h, null)));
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
        return payload;
    }

    /**
     * Returns the device of the semaphore.
     *
     * @return logical device
     */
    public LogicalDevice<?> getDevice() {
        return device;
    }

    @Override
    public TimelineSemaphore setTargetPayload(long payload) {
        this.payload = payload;
        return this;
    }

    @Override
    public TimelineSemaphore incrementTargetPayload() {
        payload++;
        return this;
    }

    @Override
    public long getNativePayload() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            return getNativePayload(stack);
        }
    }

    /**
     * Queries the payload the device has reached.
     *
     * @param stack memory stack to allocate on
     * @return current payload
     */
    public long getNativePayload(MemoryStack stack) {
        LongBuffer buf = stack.mallocLong(1);
        getNativePayload(buf);
        return buf.get(0);
    }

    /**
     * Queries the payload the device has reached into a buffer.
     *
     * @param buffer buffer to write the payload to
     * @throws IllegalStateException if the semaphore is destroyed
     */
    public void getNativePayload(LongBuffer buffer) {
        state.lock.readLock().lock();
        try {
            if (state.destroyed) {
                throw new IllegalStateException("Timeline semaphore is destroyed.");
            }
            check(vkGetSemaphoreCounterValue(device.getHandle(), handle, buffer),
                    "Failed to get semaphore counter value.");
        } finally {
            state.lock.readLock().unlock();
        }
    }

    /**
     * Creates an event for the current target payload.
     *
     * @return event
     */
    @Override
    public SignalEvent createEvent() {
        return new VulkanSignalEvent(payload);
    }

    /**
     * Vulkan {@link SignalEvent}: one payload value of a {@link VulkanTimelineSemaphore}. As a {@link Semaphore}, it always waits for
     * or signals that value, even after the semaphore's target payload has changed.
     */
    public class VulkanSignalEvent implements SignalEvent {

        private final long payload;

        private VulkanSignalEvent(long payload) {
            this.payload = payload;
        }

        @Override
        public long getSemaphoreObject() {
            return handle;
        }

        @Override
        public long getTargetPayload() {
            return payload;
        }

        @Override
        public TimelineSemaphore getSemaphore() {
            return VulkanTimelineSemaphore.this;
        }

        /**
         * Returns true if this event has been signaled.
         *
         * @return true if signaled
         * @see #signaled(MemoryStack)
         */
        @Override
        public boolean signaled() {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                return signaled(stack);
            }
        }

        /**
         * Returns true if this event has been signaled.
         *
         * @param stack memory stack
         * @return true if signaled
         */
        @Override
        public boolean signaled(MemoryStack stack) {
            state.lock.readLock().lock();
            try {
                if (state.destroyed) {
                    return true;
                }
                LongBuffer buf = stack.mallocLong(1);
                check(vkGetSemaphoreCounterValue(device.getHandle(), handle, buf),
                        "Failed to get semaphore counter value.");
                return buf.get(0) >= payload;
            } finally {
                state.lock.readLock().unlock();
            }
        }

        /**
         * Blocks for the specified amount of time until this event is signaled.
         * If {@code waitMillis} is zero, this method returns immediately.
         *
         * @param waitMillis milliseconds to wait before a timeout occurs (unless set to zero)
         * @return true if the event was signaled inside the specified wait time
         * @see #awaitSignal(MemoryStack, long)
         */
        @Override
        public boolean awaitSignal(long waitMillis) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                return awaitSignal(stack, waitMillis);
            }
        }

        /**
         * Blocks for the specified amount of time until this event is signaled. Note that
         * if the time is set to zero, this method returns immediately.
         *
         * @param stack memory stack
         * @param waitMillis milliseconds to wait before a timeout occurs
         * @return true if the event was signaled inside the specified wait time, which is
         * always the case for a nonzero wait time
         * @throws RuntimeException if a nonzero wait time passes without the event being signaled
         */
        @Override
        public boolean awaitSignal(MemoryStack stack, long waitMillis) {
            VkSemaphoreWaitInfo wait = VkSemaphoreWaitInfo.calloc(stack)
                    .sType$Default()
                    .semaphoreCount(1)
                    .pSemaphores(stack.longs(handle))
                    .pValues(stack.longs(payload));
            int result;
            // held for the whole wait, so the semaphore is not destroyed while the driver waits on it
            state.lock.readLock().lock();
            try {
                if (state.destroyed) {
                    return true;
                }
                result = vkWaitSemaphores(device.getHandle(), wait, TimeUnit.MILLISECONDS.toNanos(waitMillis));
            } finally {
                state.lock.readLock().unlock();
            }
            if (result == VK_TIMEOUT) {
                if (waitMillis == 0) {
                    return false;
                }
                throw new RuntimeException("Semaphore wait timed out.");
            }
            check(result, "Error on semaphore wait.");
            return true;
        }

    }

    /**
     * Whether the native semaphore still exists. Reading its counter or waiting on it holds the
     * read lock, and destroying it holds the write lock, so it is never destroyed while another
     * thread (e.g. one waiting for a command buffer to complete) is using it.
     */
    private static final class NativeState {

        private final ReadWriteLock lock = new ReentrantReadWriteLock();
        private volatile boolean destroyed = false;

        void destroy(Runnable destroyer) {
            lock.writeLock().lock();
            try {
                destroyer.run();
                destroyed = true;
            } finally {
                lock.writeLock().unlock();
            }
        }

    }

}
