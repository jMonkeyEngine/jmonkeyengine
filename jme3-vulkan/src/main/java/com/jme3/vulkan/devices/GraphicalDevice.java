package com.jme3.vulkan.devices;

import com.jme3.vulkan.commands.CommandQueue;

/**
 * Physical device with a graphics queue.
 */
public interface GraphicalDevice extends PhysicalDevice {

   /**
    * Returns the graphics queue.
    *
    * @return graphics queue
    */
   CommandQueue getGraphics();

}
