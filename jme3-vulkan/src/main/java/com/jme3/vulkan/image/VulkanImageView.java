package com.jme3.vulkan.image;

import com.jme3.image.AbstractImageView;
import com.jme3.image.ColorSwizzle;
import com.jme3.image.EngineImage;
import com.jme3.image.ImageView;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.formats.Format;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkImageViewCreateInfo;

import java.nio.LongBuffer;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK10.vkCreateImageView;
import static org.lwjgl.vulkan.VK10.vkDestroyImageView;

/**
 * {@link ImageView} that is a {@code VkImageView}, as created by Vulkan engines.
 */
public class VulkanImageView extends AbstractImageView {

    private final long handle;

    /**
     * Creates the {@code VkImageView} of a range of {@code image}.
     *
     * @param device device of the image
     * @param image image to view
     * @param type view type
     * @param format format to interpret the image as, which must be compatible with the image's
     *               format; differing formats require {@link EngineImage.Create#MutableFormat}
     * @param swizzle remapping of color components
     * @param aspects aspects to view
     * @param baseMipLevel first mip level viewed
     * @param mipLevels number of mip levels viewed
     * @param baseArrayLayer first array layer viewed
     * @param arrayLayers number of array layers viewed
     */
    public VulkanImageView(LogicalDevice<?> device, EngineImage image, Type type, Format format, ColorSwizzle swizzle,
                           Flag<EngineImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                           int baseArrayLayer, int arrayLayers) {
        super(image, type, format, swizzle, aspects, baseMipLevel, mipLevels, baseArrayLayer, arrayLayers);
        VkDevice vk = device.getHandle();
        long h = handle = createHandle(vk);
        register(() -> vkDestroyImageView(vk, h, null));
    }

    private long createHandle(VkDevice device) {
        ColorSwizzle swizzle = getSwizzle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo create = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(getImage().getHandle())
                    .viewType(getType().getEnum(VulkanEnums.instance))
                    .format(getFormat().getEnum(VulkanEnums.instance));
            create.components()
                    .r(swizzle.getR().getEnum(VulkanEnums.instance))
                    .g(swizzle.getG().getEnum(VulkanEnums.instance))
                    .b(swizzle.getB().getEnum(VulkanEnums.instance))
                    .a(swizzle.getA().getEnum(VulkanEnums.instance));
            create.subresourceRange()
                    .aspectMask(VulkanEnums.instance.getImageAspectFlag(getAspects()))
                    .baseMipLevel(getBaseMipLevel())
                    .levelCount(getMipLevels())
                    .baseArrayLayer(getBaseArrayLayer())
                    .layerCount(getArrayLayers());
            LongBuffer ptr = stack.mallocLong(1);
            check(vkCreateImageView(device, create, null, ptr), "Failed to create image view.");
            return ptr.get(0);
        }
    }

    @Override
    public long getHandle() {
        return handle;
    }

}
