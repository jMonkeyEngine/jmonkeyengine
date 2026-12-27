package com.jme3.sync;

import com.jme3.util.destruction.Destructable;
import com.jme3.vulkan.sync.VulkanTimelineSemaphore;
import org.lwjgl.system.MemoryStack;

/**
 * Timeline semaphore: a counter on the device that submissions signal by raising it to a payload
 * value, and wait on until it reaches one. Created by a graphics backend through
 * {@link com.jme3.backend.Engine#createTimelineSemaphore(long)}.
 *
 * <p>Using the semaphore directly waits for or signals its current target payload. To refer to
 * one particular payload after the target has moved on, use a {@link SignalEvent}.</p>
 *
 * <p>Once the semaphore is destroyed, every {@link SignalEvent} of it counts as signaled: a
 * semaphore may only be destroyed after every submission signaling it has completed. This lets
 * resources whose last access was signaled by a semaphore be destroyed after it, which
 * {@link com.jme3.util.destruction.ResourceLifecycle#flush()} does in no particular order.</p>
 *
 * @see VulkanTimelineSemaphore
 */
public interface TimelineSemaphore extends Semaphore, Destructable {

    /**
     * Sets the payload that using this semaphore directly waits for or signals.
     *
     * @param payload target payload
     * @return this semaphore
     */
    TimelineSemaphore setTargetPayload(long payload);

    /**
     * Increments the payload that using this semaphore directly waits for or signals.
     *
     * @return this semaphore
     */
    TimelineSemaphore incrementTargetPayload();

    /**
     * Reads the counter's current value on the device.
     *
     * @return current counter value
     * @throws IllegalStateException if the semaphore is destroyed
     */
    long getNativePayload();

    /**
     * Creates an event for the current target payload.
     *
     * @return event
     */
    SignalEvent createEvent();

    /**
     * One payload value of a {@link TimelineSemaphore}. As a {@link Semaphore}, it always waits for
     * or signals that value, even after the semaphore's target payload has changed.
     */
    interface SignalEvent extends Semaphore {

        /**
         * @return semaphore this event is a payload of
         */
        TimelineSemaphore getSemaphore();

        /**
         * Returns true if this event has been signaled, or its semaphore is destroyed.
         *
         * @return true if signaled
         */
        boolean signaled();

        /**
         * Returns true if this event has been signaled, or its semaphore is destroyed.
         *
         * @param stack memory stack, for implementations that need native memory
         * @return true if signaled
         */
        default boolean signaled(MemoryStack stack) {
            return signaled();
        }

        /**
         * Blocks for the specified amount of time until this event is signaled. If
         * {@code waitMillis} is zero, this method returns immediately.
         *
         * @param waitMillis milliseconds to wait before a timeout occurs (unless set to zero)
         * @return true if the event was signaled inside the specified wait time, which is
         * always the case for a nonzero wait time
         * @throws RuntimeException if a nonzero wait time passes without the event being signaled
         */
        boolean awaitSignal(long waitMillis);

        /**
         * Like {@link #awaitSignal(long)}.
         *
         * @param stack memory stack, for implementations that need native memory
         * @param waitMillis milliseconds to wait before a timeout occurs (unless set to zero)
         * @return true if the event was signaled inside the specified wait time
         */
        default boolean awaitSignal(MemoryStack stack, long waitMillis) {
            return awaitSignal(waitMillis);
        }

    }

}
