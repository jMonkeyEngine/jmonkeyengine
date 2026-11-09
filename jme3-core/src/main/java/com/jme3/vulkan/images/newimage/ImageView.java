package com.jme3.vulkan.images.newimage;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.formats.EnumInterpreter;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkImageViewCreateInfo;

import java.nio.LongBuffer;

import static com.jme3.renderer.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK10.*;

/**
 * A view of a range of an {@link EngineImage}'s mip levels, array layers and aspects. A view is
 * a dependent of its image, so destroying the image also destroys the view.
 *
 * @param <T> type of image viewed
 */
public class ImageView <T extends EngineImage> implements Destructable {

    public enum Type {

        OneDimensional,
        TwoDimensional,
        ThreeDimensional,
        OneDimensionalArray,
        TwoDimensionalArray,
        Cube,
        CubeArray;

        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getImageViewTypeEnum(this);
        }

        /**
         * Detects the view type that sees all of {@code image}. A cube-compatible 2D image whose
         * layer count is a multiple of 6 is viewed as a cube (6 layers) or cube array; other images
         * with more than one layer are viewed as arrays.
         *
         * @param image image to view
         * @return view type
         */
        public static Type of(EngineImage image) {
            int layers = image.getArrayLayers();
            switch (image.getType()) {
                case OneDemensional:
                    return layers > 1 ? OneDimensionalArray : OneDimensional;
                case TwoDimensional:
                    if (image.getCreateFlags().contains(EngineImage.Create.CubeCompatible) && layers % 6 == 0) {
                        return layers == 6 ? Cube : CubeArray;
                    }
                    return layers > 1 ? TwoDimensionalArray : TwoDimensional;
                case ThreeDimensional:
                    return ThreeDimensional;
                default:
                    throw new UnsupportedOperationException("Unsupported image type: " + image.getType());
            }
        }

    }

    private final T image;
    private final Type type;
    private final long handle;
    private final Format format;
    private final ColorSwizzle swizzle;
    private final Flag<EngineImage.Aspect> aspects;
    private final int baseMipLevel, mipLevels;
    private final int baseArrayLayer, arrayLayers;
    private final ResourceLifecycle lifecycle;

    /**
     * Creates a view that sees every mip level, array layer and aspect of {@code image}, with
     * the {@link Type#of(EngineImage) detected} view type.
     *
     * @param image image to view
     */
    public ImageView(T image) {
        this(image, Type.of(image));
    }

    /**
     * Creates a view of {@code type} that sees every mip level, array layer and aspect of
     * {@code image}.
     *
     * @param image image to view
     * @param type view type
     */
    public ImageView(T image, Type type) {
        this(image, type, image.getFormat(), ColorSwizzle.NORMAL, image.getFormat().getAspects().getImageAspect(),
                0, image.getMipLevels(), 0, image.getArrayLayers());
    }

    /**
     * Creates a view of {@code image} that sees only {@code aspects}, such as only the depth
     * aspect of a depth/stencil image.
     *
     * @param image image to view
     * @param type view type
     * @param aspects aspects to view
     */
    public ImageView(T image, Type type, Flag<EngineImage.Aspect> aspects) {
        this(image, type, image.getFormat(), ColorSwizzle.NORMAL, aspects,
                0, image.getMipLevels(), 0, image.getArrayLayers());
    }

    /**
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
    public ImageView(T image, Type type, Format format, ColorSwizzle swizzle, Flag<EngineImage.Aspect> aspects,
                     int baseMipLevel, int mipLevels, int baseArrayLayer, int arrayLayers) {
        this.image = image;
        this.type = type;
        this.format = format;
        this.swizzle = new ColorSwizzle(swizzle);
        this.aspects = aspects;
        this.baseMipLevel = baseMipLevel;
        this.mipLevels = mipLevels;
        this.baseArrayLayer = baseArrayLayer;
        this.arrayLayers = arrayLayers;
        VkDevice device = image.getDevice().getHandle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo create = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(image.getHandle())
                    .viewType(type.getEnum(VulkanEnums.instance))
                    .format(format.getEnum(VulkanEnums.instance));
            create.components()
                    .r(swizzle.getR().getEnum(VulkanEnums.instance))
                    .g(swizzle.getG().getEnum(VulkanEnums.instance))
                    .b(swizzle.getB().getEnum(VulkanEnums.instance))
                    .a(swizzle.getA().getEnum(VulkanEnums.instance));
            create.subresourceRange()
                    .aspectMask(aspects.bits())
                    .baseMipLevel(baseMipLevel)
                    .levelCount(mipLevels)
                    .baseArrayLayer(baseArrayLayer)
                    .layerCount(arrayLayers);
            LongBuffer ptr = stack.mallocLong(1);
            check(vkCreateImageView(device, create, null, ptr), "Failed to create image view.");
            handle = ptr.get(0);
        }
        long h = handle;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroyImageView(device, h, null));
        image.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    public T getImage() {
        return image;
    }

    public Type getType() {
        return type;
    }

    public long getHandle() {
        return handle;
    }

    public Format getFormat() {
        return format;
    }

    public ColorSwizzle getSwizzle() {
        return swizzle;
    }

    public Flag<EngineImage.Aspect> getAspects() {
        return aspects;
    }

    public int getBaseMipLevel() {
        return baseMipLevel;
    }

    public int getMipLevels() {
        return mipLevels;
    }

    public int getBaseArrayLayer() {
        return baseArrayLayer;
    }

    public int getArrayLayers() {
        return arrayLayers;
    }

}
