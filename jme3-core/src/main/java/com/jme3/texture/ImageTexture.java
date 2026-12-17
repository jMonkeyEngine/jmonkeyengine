package com.jme3.texture;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.images.newimage.*;

import java.util.Objects;

/**
 * {@link Texture} that owns its image: destroying the texture destroys the image and the view.
 * The sampler is not owned, since samplers are meant to be shared between textures.
 * <p>
 * One class covers every kind of texture: the image's {@link ImageInfo} decides whether it is 1D,
 * 2D or 3D, and how many array layers it has, and the view sees all of it as the matching
 * {@link ImageView.Type#of(EngineImage) view type}, e.g. a 2D image with several layers is
 * viewed as a 2D array, and a {@link ImageInfo#setCubeCompatible() cube compatible} one with 6
 * layers as a cube map. This replaces OpenGL's {@code Texture2D}, {@code Texture3D} and
 * {@code TextureArray}, whose wrap and filter settings are now the sampler's.
 * <p>
 * To pair a sampler with a view the texture should not own, such as a view of a frame
 * buffer's attachment, use {@link BasicTexture}.
 */
public class ImageTexture implements Texture, Destructable {

    private final ImageView view;
    private final Sampler sampler;

    /**
     * Creates a texture that views all of {@code image} as {@code viewType}, and takes
     * ownership of it, e.g. to view a single layer image as a one layer array.
     *
     * @param view image to view
     * @param sampler sampler to read the image with, not owned
     */
    public ImageTexture(ImageView view, Sampler sampler) {
        this.view = view;
        this.sampler = Objects.requireNonNull(sampler);
    }

    @Override
    public Sampler getSampler() {
        return sampler;
    }

    @Override
    public ImageView getView() {
        return view;
    }

    /**
     * Gets the lifecycle of the image, which destroys the view along with it.
     *
     * @return lifecycle of the image
     */
    @Override
    public ResourceLifecycle getLifecycle() {
        return view.getImage().getLifecycle();
    }

}
