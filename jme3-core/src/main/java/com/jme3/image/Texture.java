package com.jme3.image;

/**
 * Combination of a {@link Sampler} with an {@link ImageView}, as read by shaders through a
 * combined image sampler descriptor.
 *
 * @see BasicTexture
 */
public interface Texture {

    Sampler getSampler();

    ImageView getView();

    default EngineImage getImage() {
        return getView().getImage();
    }

    default void destroy() {
        getSampler().destroy();
        getView().destroy();
    }

}
