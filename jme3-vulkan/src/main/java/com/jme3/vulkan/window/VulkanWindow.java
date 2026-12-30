package com.jme3.vulkan.window;

import com.jme3.vulkan.window.surface.Surface;
import com.jme3.window.Window;

/**
 * Window that Vulkan presents to through a surface.
 */
public interface VulkanWindow extends Window {

    /**
     * Returns the surface of the window.
     *
     * @return surface
     */
    Surface getSurface();

}
