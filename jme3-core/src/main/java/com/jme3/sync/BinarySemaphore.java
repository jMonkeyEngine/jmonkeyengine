package com.jme3.sync;

import com.jme3.util.destruction.Destructable;
import com.jme3.vulkan.sync.VulkanBinarySemaphore;

/**
 * Binary semaphore: signaled by one submission and waited on by one later submission. Created by a
 * graphics backend through {@link com.jme3.backend.Engine#createSemaphore()}.
 * <p>
 * Binary semaphores have no payload, so their {@link #getTargetPayload() target payload} is always
 * zero.
 *
 * @see VulkanBinarySemaphore
 */
public interface BinarySemaphore extends Semaphore, Destructable {

    @Override
    default long getTargetPayload() {
        return 0;
    }

}
