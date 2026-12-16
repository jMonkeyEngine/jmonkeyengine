package com.jme3.vulkan.images.newimage;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.images.ColorSwizzle;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkImageViewCreateInfo;

import java.nio.LongBuffer;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK10.vkCreateImageView;
import static org.lwjgl.vulkan.VK10.vkDestroyImageView;

/**
 * {@code VkImageView} behind an {@link ImageView} of an image on a Vulkan device. Created by the
 * default {@link EngineImage#createNativeView(ImageView)}.
 */
public final class VulkanNativeView implements ImageView.Native {

    private final VkDevice device;
    private final long handle;

    private VulkanNativeView(VkDevice device, long handle) {
        this.device = device;
        this.handle = handle;
    }

    /**
     * Creates the {@code VkImageView} of {@code view} on the device of its image.
     *
     * @param view view to create the native object of, whose properties are all set
     * @return the native view
     */
    public static VulkanNativeView create(ImageView view) {
        EngineImage image = view.getImage();
        VkDevice device = image.getDevice().getHandle();
        ColorSwizzle swizzle = view.getSwizzle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo create = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(image.getHandle())
                    .viewType(view.getType().getEnum(VulkanEnums.instance))
                    .format(view.getFormat().getEnum(VulkanEnums.instance));
            create.components()
                    .r(swizzle.getR().getEnum(VulkanEnums.instance))
                    .g(swizzle.getG().getEnum(VulkanEnums.instance))
                    .b(swizzle.getB().getEnum(VulkanEnums.instance))
                    .a(swizzle.getA().getEnum(VulkanEnums.instance));
            create.subresourceRange()
                    .aspectMask(view.getAspects().bits())
                    .baseMipLevel(view.getBaseMipLevel())
                    .levelCount(view.getMipLevels())
                    .baseArrayLayer(view.getBaseArrayLayer())
                    .layerCount(view.getArrayLayers());
            LongBuffer ptr = stack.mallocLong(1);
            check(vkCreateImageView(device, create, null, ptr), "Failed to create image view.");
            return new VulkanNativeView(device, ptr.get(0));
        }
    }

    @Override
    public long getHandle() {
        return handle;
    }

    @Override
    public void destroy() {
        vkDestroyImageView(device, handle, null);
    }

}
