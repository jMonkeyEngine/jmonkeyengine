package com.jme3.image;

import com.jme3.asset.AssetKey;

/**
 * Asset key of an image, with options for how it is loaded.
 */
public class ImageKey extends AssetKey<GpuImage> {

    private boolean flip;
    private boolean srgb = true;

    /**
     * Creates a key for an sRGB image, loaded unflipped.
     *
     * @param name path of the image
     */
    public ImageKey(String name) {
        this(name, false);
    }

    /**
     * Creates a key for an sRGB image.
     *
     * @param name path of the image
     * @param flip true to flip the image vertically
     */
    public ImageKey(String name, boolean flip) {
        super(name);
        this.flip = flip;
    }

    /**
     * Creates a key.
     *
     * @param name path of the image
     * @param flip true to flip the image vertically
     * @param srgb true if the image holds sRGB encoded colors, false if it holds linear data
     *             such as normals or roughness
     */
    public ImageKey(String name, boolean flip, boolean srgb) {
        super(name);
        this.flip = flip;
        this.srgb = srgb;
    }

    /**
     * Sets the flip.
     *
     * @param flip flip
     */
    public void setFlip(boolean flip) {
        this.flip = flip;
    }

    /**
     * Returns the flip flag.
     *
     * @return flip flag
     */
    public boolean isFlip() {
        return flip;
    }

    /**
     * Sets whether the image holds sRGB encoded colors (the default), or linear data such as
     * normals or roughness. Image loaders store 8 bit sRGB images in sRGB formats, which are
     * decoded to linear values when sampled, and linear images in UNorm formats.
     *
     * @param srgb true for sRGB encoded colors, false for linear data
     */
    public void setSrgb(boolean srgb) {
        this.srgb = srgb;
    }

    /**
     * Returns the srgb flag.
     *
     * @return srgb flag
     */
    public boolean isSrgb() {
        return srgb;
    }

    // flipped and unflipped, or sRGB and linear, loads of the same image are different assets
    @Override
    public boolean equals(Object o) {
        return super.equals(o) && flip == ((ImageKey) o).flip && srgb == ((ImageKey) o).srgb;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * super.hashCode() + Boolean.hashCode(flip)) + Boolean.hashCode(srgb);
    }

}
