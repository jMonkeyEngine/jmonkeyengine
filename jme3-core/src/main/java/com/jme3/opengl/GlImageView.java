package com.jme3.opengl;

import com.jme3.texture.GlImage;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.AbstractImageView;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.util.Flag;

/**
 * {@link com.jme3.vulkan.images.newimage.ImageView ImageView} of an OpenGL image, as created by
 * {@link GlEngine#createImageView(EngineImage, Type, Format, ColorSwizzle, Flag, int, int, int, int)}.
 * <p>
 * The view's handle is an OpenGL texture name: the image's own texture when the view sees all of
 * it as it is, otherwise a texture view of it, which is created on the engine's thread when the
 * handle is first asked for. Where texture views are unavailable, and for {@link GlImage}s,
 * whose textures have mutable storage, every view sees the whole texture.
 */
public class GlImageView extends AbstractImageView {

    private final Backing backing;

    /**
     * @param engine engine that created {@code image}
     * @param image image to view, a {@link GlEngineImage} of {@code engine} or a {@link GlImage}
     * @param type view type
     * @param format format to interpret the image as
     * @param swizzle remapping of color components
     * @param aspects aspects to view
     * @param baseMipLevel first mip level viewed
     * @param mipLevels number of mip levels viewed
     * @param baseArrayLayer first array layer viewed
     * @param arrayLayers number of array layers viewed
     * @throws IllegalArgumentException if {@code image} is not an OpenGL image of {@code engine}
     */
    public GlImageView(GlEngine engine, EngineImage image, Type type, Format format, ColorSwizzle swizzle,
                       Flag<EngineImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                       int baseArrayLayer, int arrayLayers) {
        super(image, type, format, swizzle, aspects, baseMipLevel, mipLevels, baseArrayLayer, arrayLayers);
        if (image instanceof GlEngineImage) {
            GlEngineImage glImage = (GlEngineImage) image;
            if (glImage.getEngine() != engine) {
                throw new IllegalArgumentException("Image was created by a different engine.");
            }
            backing = glImage.createViewBacking(this);
        } else if (image instanceof GlImage) {
            backing = new LegacyTexture((GlImage) image);
        } else {
            throw new IllegalArgumentException("Not an OpenGL image: " + image);
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        Backing b = backing;
        register(b::destroy);
    }

    @Override
    public long getHandle() {
        return backing.getHandle();
    }

    /**
     * The OpenGL object behind a {@link GlImageView}. It must not reference the view, which
     * would keep the view's leak backstop from ever seeing it.
     */
    interface Backing {

        /**
         * @return OpenGL texture name of the view
         */
        long getHandle();

        /**
         * Destroys the OpenGL object, if the view owns one. Called once, when the view's
         * lifecycle runs its destroyer.
         */
        void destroy();

    }

    /**
     * Backing that is the texture of a {@link GlImage}, which is created lazily by the image, so
     * its name is read each time.
     */
    private static final class LegacyTexture implements Backing {

        private final GlImage image;

        LegacyTexture(GlImage image) {
            this.image = image;
        }

        @Override
        public long getHandle() {
            return image.getHandle();
        }

        @Override
        public void destroy() {
            // the texture belongs to the image
        }

    }

}
