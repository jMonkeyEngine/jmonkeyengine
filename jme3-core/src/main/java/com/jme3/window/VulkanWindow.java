package com.jme3.window;

import com.jme3.vulkan.surface.Surface;

public interface VulkanWindow extends Window {

    Surface getSurface();

}
