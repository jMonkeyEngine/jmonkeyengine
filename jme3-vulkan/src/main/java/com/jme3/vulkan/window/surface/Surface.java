package com.jme3.vulkan.window.surface;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.devices.DeviceFilter;
import com.jme3.vulkan.devices.PhysicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VkInstance;

import java.nio.IntBuffer;
import java.nio.LongBuffer;

import static org.lwjgl.sdl.SDLError.SDL_GetError;
import static org.lwjgl.sdl.SDLVulkan.SDL_Vulkan_CreateSurface;

/**
 * Vulkan surface of an SDL window, which must have been created with {@code SDL_WINDOW_VULKAN}. The surface lives until it or its instance is destroyed.
 */
public class Surface implements Destructable, DeviceFilter {

    private final VulkanInstance instance;
    private final long window;
    /**
     * {@code VkSurfaceKHR} handle.
     */
    private final long object;
    private final ResourceLifecycle lifecycle;

    /**
     * Creates a surface for a window.
     *
     * @param instance instance, with the SDL surface extensions enabled
     * @param window SDL window handle
     */
    public Surface(VulkanInstance instance, long window) {
        this.instance = instance;
        this.window = window;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer ptr = stack.mallocLong(1);
            if (!SDL_Vulkan_CreateSurface(window, instance.getHandle(), null, ptr)) {
                throw new RuntimeException("Failed to create surface for SDL window: " + SDL_GetError());
            }
            object = ptr.get(0);
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        VkInstance instanceHandle = instance.getHandle();
        long handle = object;
        lifecycle = new ResourceLifecycle(this, () -> KHRSurface.vkDestroySurfaceKHR(instanceHandle, handle, null));
        instance.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public Float evaluateDevice(PhysicalDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer count = stack.mallocInt(1);
            KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(device.getHandle(), object, count, null);
            if (count.get(0) == 0) {
                System.out.println("Reject device by surface support (formats)");
                return null;
            }
            KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(device.getHandle(), object, count, null);
            if (count.get(0) == 0) {
                System.out.println("Reject device by surface support (present modes)");
                return null;
            }
            return 0f;
        }
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Returns the surface handle.
     *
     * @return {@code VkSurfaceKHR} handle
     */
    public long getHandle() {
        return object;
    }

    /**
     * Returns the instance of the surface.
     *
     * @return Vulkan instance
     */
    public VulkanInstance getInstance() {
        return instance;
    }

    /**
     * Returns the SDL window of the surface.
     *
     * @return SDL window handle
     */
    public long getWindowHandle() {
        return window;
    }

}
