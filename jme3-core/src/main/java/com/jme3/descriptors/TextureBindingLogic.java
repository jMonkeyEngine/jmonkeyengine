package com.jme3.descriptors;

import com.jme3.image.Texture;

/**
 * Binds the view, sampler and current layout of a {@link Texture}, for combined image sampler
 * descriptors. A null texture is written as the placeholder texture if one was given, otherwise
 * as a null artifact, which backends write as a null view and sampler.
 *
 * @see DescriptorPlaceholders
 */
public class TextureBindingLogic implements BindingLogic<Texture, ImageArtifact> {

    private final Texture placeholder;

    /**
     * Creates logic that writes descriptors without a texture as null views and samplers.
     */
    public TextureBindingLogic() {
        this(null);
    }

    /**
     * Creates logic writing a placeholder to descriptors without a texture.
     *
     * @param placeholder texture written to descriptors without a texture, or null to write nulls
     */
    public TextureBindingLogic(Texture placeholder) {
        this.placeholder = placeholder;
    }

    @Override
    public ImageArtifact apply(Texture texture) {
        if (texture == null) {
            texture = placeholder;
        }
        return texture != null ? new ImageArtifact(texture.getView().getHandle(), texture.getSampler().getHandle(),
                texture.getImage().getLayout()) : null;
    }

}
