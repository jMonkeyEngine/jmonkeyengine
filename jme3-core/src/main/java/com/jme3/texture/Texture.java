package com.jme3.texture;

import com.jme3.image.BasicTexture;
import com.jme3.image.EngineImage;
import com.jme3.image.ImageView;
import com.jme3.image.Sampler;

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
