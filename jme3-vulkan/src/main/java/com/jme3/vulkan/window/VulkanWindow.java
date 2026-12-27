package com.jme3.vulkan.window;

import com.jme3.vulkan.window.surface.Surface;
import com.jme3.window.Window;

public interface VulkanWindow extends Window {

    Surface getSurface();

}
