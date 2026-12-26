package com.jme3.texture;

import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;

/**
 * Combination of a {@link Sampler} with an {@link ImageView}, as read by shaders through a
 * combined image sampler descriptor.
 *
 * @see com.jme3.vulkan.images.newimage.BasicTexture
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
