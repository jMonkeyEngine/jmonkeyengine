package com.jme3.image;

import com.jme3.util.destruction.Destructable;
import com.jme3.pipeline.CompareOp;

/**
 * Describes how shaders read texels from an {@link ImageView}.
 *
 * @see com.jme3.vulkan.image.VulkanSampler
 */
public interface Sampler extends Destructable {

    /** Indices of the U, V and W axes in {@link #getEdgeModes()}. */
    int U_AXIS = 0, V_AXIS = 1, W_AXIS = 2;

    /**
     * Returns the graphics API handle.
     *
     * @return handle
     */
    long getHandle();

    /**
     * Returns the filter between mip levels.
     *
     * @return mipmap mode
     */
    MipmapMode getMipmapMode();

    /**
     * Returns the minification filter.
     *
     * @return filter
     */
    FilterMode getMinFilter();

    /**
     * Returns the magnification filter.
     *
     * @return filter
     */
    FilterMode getMagFilter();

    /**
     * Returns the address mode of each axis.
     *
     * @return address modes, indexed by {@link #U_AXIS}, {@link #V_AXIS} and {@link #W_AXIS}
     */
    AddressMode[] getEdgeModes();

    /**
     * Returns the address mode along U.
     *
     * @return address mode
     */
    default AddressMode getEdgeModeU() {
        return getEdgeModes()[U_AXIS];
    }

    /**
     * Returns the address mode along V.
     *
     * @return address mode
     */
    default AddressMode getEdgeModeV() {
        return getEdgeModes()[V_AXIS];
    }

    /**
     * Returns the address mode along W.
     *
     * @return address mode
     */
    default AddressMode getEdgeModeW() {
        return getEdgeModes()[W_AXIS];
    }

    /**
     * Returns the maximum anisotropy.
     *
     * @return anisotropy
     */
    float getAnisotropy();

    /**
     * Returns the border color.
     *
     * @return border color
     */
    BorderColor getBorderColor();

    /**
     * Returns the comparison applied to depth reads.
     *
     * @return compare op
     */
    CompareOp getCompare();

    /**
     * Returns the bias added to the computed mip level.
     *
     * @return LOD bias
     */
    float getLodBias();

    /**
     * Returns the lowest mip level sampled.
     *
     * @return minimum LOD
     */
    float getMinLod();

    /**
     * Returns the highest mip level sampled.
     *
     * @return maximum LOD
     */
    float getMaxLod();

    /**
     * Tests whether coordinates are in texels rather than normalized.
     *
     * @return true for unnormalized coordinates
     */
    boolean isUnnormalizedCoords();

}
