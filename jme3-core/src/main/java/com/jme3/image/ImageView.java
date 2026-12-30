package com.jme3.image;

import com.jme3.util.destruction.Destructable;
import com.jme3.formats.EnumInterpreter;
import com.jme3.formats.Format;
import com.jme3.util.Flag;

/**
 * A view of a range of an {@link GpuImage}'s mip levels, array layers and aspects. A view is
 * a dependent of its image, so destroying the image also destroys the view.
 * <p>
 * Views are created by the {@link com.jme3.backend.Engine Engine} of the image's graphics API,
 * through {@link com.jme3.backend.Engine#createImageView(GpuImage, Type, Format, ColorSwizzle,
 * Flag, int, int, int, int) Engine.createImageView}, which returns that API's implementation.
 *
 * @see AbstractImageView
 */
public interface ImageView extends Destructable {

    /**
     * Type of an image view.
     */
    public enum Type {

        /** One-dimensional. */
        OneDimensional,
        /** Two-dimensional. */
        TwoDimensional,
        /** Three-dimensional. */
        ThreeDimensional,
        /** Array of one-dimensional layers. */
        OneDimensionalArray,
        /** Array of two-dimensional layers. */
        TwoDimensionalArray,
        /** Cube map of six layers. */
        Cube,
        /** Array of cube maps. */
        CubeArray;

        /**
         * Returns the graphics API value of this type.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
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
        public static Type of(GpuImage image) {
            int layers = image.getArrayLayers();
            switch (image.getType()) {
                case OneDemensional:
                    return layers > 1 ? OneDimensionalArray : OneDimensional;
                case TwoDimensional:
                    if (image.getCreateFlags().contains(GpuImage.Create.CubeCompatible) && layers % 6 == 0) {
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
     * Returns the viewed image.
     *
     * @return image this view sees
     */
    GpuImage getImage();

    /**
     * Returns the view type.
     *
     * @return how the viewed range is interpreted
     */
    Type getType();

    /**
     * Returns the graphics API handle.
     *
     * @return graphics API handle of this view, which may only be available once the image's
     * own object exists
     */
    long getHandle();

    /**
     * Returns the view format.
     *
     * @return format the image is interpreted as
     */
    Format getFormat();

    /**
     * Returns the swizzle.
     *
     * @return remapping of color components
     */
    ColorSwizzle getSwizzle();

    /**
     * Returns the aspects viewed.
     *
     * @return aspects viewed
     */
    Flag<GpuImage.Aspect> getAspects();

    /**
     * Returns the first mip level viewed.
     *
     * @return first mip level viewed
     */
    int getBaseMipLevel();

    /**
     * Returns the number of mip levels viewed.
     *
     * @return number of mip levels viewed
     */
    int getMipLevels();

    /**
     * Returns the first array layer viewed.
     *
     * @return first array layer viewed
     */
    int getBaseArrayLayer();

    /**
     * Returns the number of array layers viewed.
     *
     * @return number of array layers viewed
     */
    int getArrayLayers();

}
