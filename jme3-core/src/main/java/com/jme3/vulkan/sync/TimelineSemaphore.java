package com.jme3.vulkan.sync;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreTypeCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreWaitInfo;

import java.nio.LongBuffer;
import java.util.concurrent.TimeUnit;

import static com.jme3.renderer.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK12.*;

/**
 * Timeline semaphore, destroyed along with its device. Requires the {@code timelineSemaphore}
 * device feature.
 *
 * <p>Using the semaphore directly waits for or signals its current target payload. To refer to
 * one particular payload after the target has moved on, use a {@link SignalEvent}.</p>
 */
public class TimelineSemaphore implements Semaphore, Destructable {

    private final LogicalDevice<?> device;
    private final long handle;
    private final ResourceLifecycle lifecycle;
    private long payload;

    public TimelineSemaphore(LogicalDevice<?> device) {
        this(device, 0);
    }

    public TimelineSemaphore(LogicalDevice<?> device, long payload) {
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
        return payload;
    }

    public LogicalDevice<?> getDevice() {
        return device;
    }

    public TimelineSemaphore setTargetPayload(long payload) {
        this.payload = payload;
        return this;
    }

    public TimelineSemaphore incrementTargetPayload() {
        payload++;
        return this;
    }

    public long getNativePayload() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            return getNativePayload(stack);
        }
    }

    public long getNativePayload(MemoryStack stack) {
        LongBuffer buf = stack.mallocLong(1);
        getNativePayload(buf);
        return buf.get(0);
    }

    public void getNativePayload(LongBuffer buffer) {
        check(vkGetSemaphoreCounterValue(device.getHandle(), handle, buffer),
                "Failed to get semaphore counter value.");
    }

    /**
     * Creates an event for the current target payload.
     *
     * @return event
     */
    public SignalEvent createEvent() {
        return new SignalEvent(payload);
    }

    /**
     * One payload value of a {@link TimelineSemaphore}. As a {@link Semaphore}, it always waits for
     * or signals that value, even after the semaphore's target payload has changed.
     */
    public class SignalEvent implements Semaphore {

        private final long payload;

        private SignalEvent(long payload) {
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

        public TimelineSemaphore getSemaphore() {
            return TimelineSemaphore.this;
        }

        /**
         * Returns true if this event has been signaled.
         *
         * @return true if signaled
         * @see #signaled(MemoryStack)
         */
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
        public boolean signaled(MemoryStack stack) {
            return getNativePayload(stack) >= payload;
        }

        /**
         * Blocks for the specified amount of time until this event is signaled.
         * If {@code waitMillis} is zero, this method returns immediately.
         *
         * @param waitMillis milliseconds to wait before a timeout occurs (unless set to zero)
         * @return true if the event was signaled inside the specified wait time
         * @see #awaitSignal(MemoryStack, long)
         */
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
        public boolean awaitSignal(MemoryStack stack, long waitMillis) {
            VkSemaphoreWaitInfo wait = VkSemaphoreWaitInfo.calloc(stack)
                    .sType$Default()
                    .semaphoreCount(1)
                    .pSemaphores(stack.longs(handle))
                    .pValues(stack.longs(payload));
            int result = vkWaitSemaphores(device.getHandle(), wait, TimeUnit.MILLISECONDS.toNanos(waitMillis));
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

}
