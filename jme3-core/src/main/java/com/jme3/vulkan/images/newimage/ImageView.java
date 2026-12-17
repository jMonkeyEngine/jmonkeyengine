package com.jme3.vulkan.images.newimage;

import com.jme3.util.destruction.Destructable;
import com.jme3.vulkan.formats.EnumInterpreter;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.util.Flag;

/**
 * A view of a range of an {@link EngineImage}'s mip levels, array layers and aspects. A view is
 * a dependent of its image, so destroying the image also destroys the view.
 * <p>
 * Views are created by the {@link com.jme3.backend.Engine Engine} of the image's graphics API,
 * through {@link com.jme3.backend.Engine#createImageView(EngineImage, Type, Format, ColorSwizzle,
 * Flag, int, int, int, int) Engine.createImageView}, which returns that API's implementation.
 *
 * @see AbstractImageView
 */
public interface ImageView extends Destructable {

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

    /**
     * @return image this view sees
     */
    EngineImage getImage();

    /**
     * @return how the viewed range is interpreted
     */
    Type getType();

    /**
     * @return graphics API handle of this view, which may only be available once the image's
     * own object exists
     */
    long getHandle();

    /**
     * @return format the image is interpreted as
     */
    Format getFormat();

    /**
     * @return remapping of color components
     */
    ColorSwizzle getSwizzle();

    /**
     * @return aspects viewed
     */
    Flag<EngineImage.Aspect> getAspects();

    /**
     * @return first mip level viewed
     */
    int getBaseMipLevel();

    /**
     * @return number of mip levels viewed
     */
    int getMipLevels();

    /**
     * @return first array layer viewed
     */
    int getBaseArrayLayer();

    /**
     * @return number of array layers viewed
     */
    int getArrayLayers();

}
