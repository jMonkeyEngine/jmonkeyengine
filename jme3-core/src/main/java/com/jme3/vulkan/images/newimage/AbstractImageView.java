package com.jme3.vulkan.images.newimage;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.util.Flag;

import java.util.Objects;

/**
 * Base of {@link ImageView} implementations, holding the view's properties. Subclasses create
 * their graphics API object in their constructor, then {@link #register(Runnable) register} the
 * destroyer of it, which makes the view a dependent of its image.
 */
public abstract class AbstractImageView implements ImageView {

    private final EngineImage image;
    private final Type type;
    private final Format format;
    private final ColorSwizzle swizzle;
    private final Flag<EngineImage.Aspect> aspects;
    private final int baseMipLevel, mipLevels;
    private final int baseArrayLayer, arrayLayers;
    private ResourceLifecycle lifecycle;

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
    protected AbstractImageView(EngineImage image, Type type, Format format, ColorSwizzle swizzle,
                                Flag<EngineImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                                int baseArrayLayer, int arrayLayers) {
        this.image = Objects.requireNonNull(image, "Image cannot be null.");
        this.type = Objects.requireNonNull(type, "Type cannot be null.");
        this.format = Objects.requireNonNull(format, "Format cannot be null.");
        this.swizzle = new ColorSwizzle(swizzle);
        this.aspects = Objects.requireNonNull(aspects, "Aspects cannot be null.");
        this.baseMipLevel = baseMipLevel;
        this.mipLevels = mipLevels;
        this.baseArrayLayer = baseArrayLayer;
        this.arrayLayers = arrayLayers;
    }

    /**
     * Creates this view's lifecycle with {@code destroyer} and makes it a dependent of the
     * image's. Must be called exactly once, by the subclass constructor.
     *
     * @param destroyer destroys the graphics API object; must not reference this view, or the
     *                  leak backstop could never see it
     */
    protected final void register(Runnable destroyer) {
        if (lifecycle != null) {
            throw new IllegalStateException("View is already registered.");
        }
        lifecycle = new ResourceLifecycle(this, destroyer);
        image.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        if (lifecycle == null) {
            throw new IllegalStateException("View was not registered by its constructor.");
        }
        return lifecycle;
    }

    @Override
    public EngineImage getImage() {
        return image;
    }

    @Override
    public Type getType() {
        return type;
    }

    @Override
    public Format getFormat() {
        return format;
    }

    @Override
    public ColorSwizzle getSwizzle() {
        return swizzle;
    }

    @Override
    public Flag<EngineImage.Aspect> getAspects() {
        return aspects;
    }

    @Override
    public int getBaseMipLevel() {
        return baseMipLevel;
    }

    @Override
    public int getMipLevels() {
        return mipLevels;
    }

    @Override
    public int getBaseArrayLayer() {
        return baseArrayLayer;
    }

    @Override
    public int getArrayLayers() {
        return arrayLayers;
    }

}
