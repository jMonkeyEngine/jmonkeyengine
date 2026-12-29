package com.jme3.image;

import java.util.Objects;

/**
 * {@link Texture} pairing an {@link ImageView} with a {@link Sampler}. The texture owns neither:
 * each is destroyed by its own lifecycle, and the pair is valid only while both are alive.
 */
public class BasicTexture implements Texture {

    private final ImageView view;
    private final Sampler sampler;

    /**
     * Creates a texture.
     *
     * @param view image view to sample
     * @param sampler sampler to sample the view with
     */
    public BasicTexture(ImageView view, Sampler sampler) {
        this.view = Objects.requireNonNull(view);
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

}
