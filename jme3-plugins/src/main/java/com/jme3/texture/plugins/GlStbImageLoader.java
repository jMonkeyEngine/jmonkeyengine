package com.jme3.texture.plugins;

import java.nio.ByteBuffer;

import com.jme3.asset.AssetKey;
import com.jme3.asset.TextureKey;
import com.jme3.asset.stb.StbImageLoader;
import com.jme3.opengl.GlImage;
import com.jme3.image.raster.ColorSpace;
import com.jme3.formats.Format;

/**
 * Loads images with stb_image into {@link GlImage OpenGL images}. Images are flipped if loaded
 * with a {@link TextureKey} that {@link TextureKey#isFlipY() flips them}.
 */
public class GlStbImageLoader extends StbImageLoader<GlImage> {

    @Override
    protected boolean isFlipY(AssetKey<?> key) {
        return key instanceof TextureKey && ((TextureKey) key).isFlipY();
    }

    @Override
    protected GlImage createImage(ByteBuffer data, int width, int height, Format format) {
        ColorSpace space = format.getSpace() == Format.Space.SRGB ? ColorSpace.sRGB : ColorSpace.Linear;
        return new GlImage(format, width, height, data, space);
    }

}
