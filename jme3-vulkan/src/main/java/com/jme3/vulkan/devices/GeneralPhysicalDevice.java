package com.jme3.vulkan.devices;

import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.window.surface.Surface;
import com.jme3.vulkan.window.SdlVulkanWindow;
import org.lwjgl.sdl.SDLVulkan;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VkDeviceQueueCreateInfo;
import org.lwjgl.vulkan.VkQueueFamilyProperties;

import java.nio.IntBuffer;

import static org.lwjgl.vulkan.VK10.*;

/**
 * Physical device with a graphics queue and a present queue, which may share a family. The present
 * queue presents to a given surface, or to SDL windows in general if no surface is given.
 */
public class GeneralPhysicalDevice extends AbstractPhysicalDevice implements GraphicalDevice, PresentDevice {

    private final Surface surface;
    private final QueueInfo graphics = new QueueInfo(1f);
    private final QueueInfo present = new QueueInfo(1f); // priorities must be within [0, 1]

    /**
     * Creates a device whose present queue can present to {@code surface}.
     *
     * @param instance the instance the device belongs to
     * @param surface the surface to present to
     * @param id the {@code VkPhysicalDevice} handle
     */
    public GeneralPhysicalDevice(VulkanInstance instance, Surface surface, long id) {
        super(instance, id);
        this.surface = surface;
    }

    /**
     * Creates a device whose present queue can present to SDL windows, so
     * the device can be selected before any window or surface exists. The SDL
     * video subsystem and Vulkan loader must be loaded while queue families are
     * populated, for example with {@link SdlVulkanWindow#withSdl}.
     *
     * @param instance the instance the device belongs to
     * @param id the {@code VkPhysicalDevice} handle
     */
    public GeneralPhysicalDevice(VulkanInstance instance, long id) {
        this(instance, null, id);
    }

    @Override
    public boolean populateQueueFamilyIndices() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkQueueFamilyProperties.Buffer properties = getQueueFamilyProperties();
            IntBuffer intBuf = stack.callocInt(1);
            for (int i = 0; i < properties.limit(); i++) {
                VkQueueFamilyProperties props = properties.get(i);
                if (!graphics.hasFamily() && (props.queueFlags() & VK_QUEUE_GRAPHICS_BIT) > 0) {
                    graphics.setFamilyIndex(i);
                }
                if (!present.hasFamily() && supportsPresentation(i, intBuf)) {
                    present.setFamilyIndex(i);
                }
                if (graphics.hasFamily() && present.hasFamily()) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean supportsPresentation(int queueFamily, IntBuffer intBuf) {
        if (surface == null) {
            return SDLVulkan.SDL_Vulkan_GetPresentationSupport(getInstance().getHandle(), getHandle(), queueFamily);
        }
        KHRSurface.vkGetPhysicalDeviceSurfaceSupportKHR(getHandle(), queueFamily, surface.getHandle(), intBuf);
        return intBuf.get(0) == VK_TRUE;
    }

    @Override
    public VkDeviceQueueCreateInfo.Buffer createQueueFamilyInfo(MemoryStack stack) {
        return createQueueFamilyInfo(stack, graphics, present);
    }

    @Override
    public void createQueues(LogicalDevice device) {
        graphics.generate(device);
        present.generate(device);
    }

    @Override
    public CommandQueue getGraphics() {
        return graphics.getQueue();
    }

    @Override
    public CommandQueue getPresent() {
        return present.getQueue();
    }

    @Override
    public CommandQueue getCompute() {
        return graphics.getQueue();
    }

}
