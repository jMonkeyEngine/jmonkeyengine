package com.jme3.vulkan.images.newimage;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.formats.EnumInterpreter;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.util.Flag;

/**
 * A view of a range of an {@link EngineImage}'s mip levels, array layers and aspects. A view is
 * a dependent of its image, so destroying the image also destroys the view.
 * <p>
 * The graphics API object behind the view is created by its image, through
 * {@link EngineImage#createNativeView(ImageView)}, so the same class serves every graphics backend.
 */
public class ImageView implements Destructable {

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

    private final EngineImage image;
    private final Type type;
    private final Native nativeView;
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
    public ImageView(EngineImage image) {
        this(image, Type.of(image));
    }

    /**
     * Creates a view of {@code type} that sees every mip level, array layer and aspect of
     * {@code image}.
     *
     * @param image image to view
     * @param type view type
     */
    public ImageView(EngineImage image, Type type) {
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
    public ImageView(EngineImage image, Type type, Flag<EngineImage.Aspect> aspects) {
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
    public ImageView(EngineImage image, Type type, Format format, ColorSwizzle swizzle, Flag<EngineImage.Aspect> aspects,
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
        nativeView = image.createNativeView(this);
        // the destroyer must not reference this, or the leak backstop could never see it
        Native n = nativeView;
        lifecycle = new ResourceLifecycle(this, n::destroy);
        image.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    public EngineImage getImage() {
        return image;
    }

    public Type getType() {
        return type;
    }

    /**
     * @return graphics API handle of this view
     */
    public long getHandle() {
        return nativeView.getHandle();
    }

    /**
     * @return graphics API object behind this view, as created by its image
     */
    public Native getNative() {
        return nativeView;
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

    /**
     * The graphics API object behind an {@link ImageView}, created by its image through
     * {@link EngineImage#createNativeView(ImageView)}. It must not reference the view, which
     * would keep the view's leak backstop from ever seeing it.
     */
    public interface Native {

        /**
         * @return graphics API handle of the view, which may only be available once the
         * image's own object exists
         */
        long getHandle();

        /**
         * Destroys the graphics API object. Called once, when the view's lifecycle runs its
         * destroyer.
         */
        void destroy();

    }

}
