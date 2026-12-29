package com.jme3.sync;

/**
 * Vulkan semaphore together with the payload value that waiting on or signaling it refers to.
 * Binary semaphores have no payload, so theirs is always zero.
 */
public interface Semaphore {

    /**
     * Returns the native handle.
     *
     * @return native semaphore handle
     */
    long getSemaphoreObject();

    /**
     * Gets the payload a submission waits for or signals when it uses this semaphore. The value is
     * read when the semaphore is passed to the command buffer, so later changes don't affect
     * submissions already registered.
     *
     * @return target payload value
     */
    long getTargetPayload();

}
