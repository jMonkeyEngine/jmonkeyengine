package com.jme3.vulkan.devices;

import com.jme3.vulkan.commands.CommandQueue;

/**
 * Physical device with a queue that can present to surfaces.
 */
public interface PresentDevice extends PhysicalDevice {

    /**
     * Returns the present queue.
     *
     * @return present queue
     */
    CommandQueue getPresent();

}
