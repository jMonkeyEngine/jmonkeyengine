package com.jme3.image;

/**
 * Combination of a {@link Sampler} with an {@link ImageView}, as read by shaders through a
 * combined image sampler descriptor.
 *
 * @see BasicTexture
 */
public interface Texture {

    /**
     * Returns the sampler.
     *
     * @return sampler
     */
    Sampler getSampler();

    /**
     * Returns the image view.
     *
     * @return image view
     */
    ImageView getView();

    /**
     * Returns the image of the view.
     *
     * @return image
     */
    default GpuImage getImage() {
        return getView().getImage();
    }

    /**
     * Destroys the sampler and the view.
     */
    default void destroy() {
        getSampler().destroy();
        getView().destroy();
    }

}
