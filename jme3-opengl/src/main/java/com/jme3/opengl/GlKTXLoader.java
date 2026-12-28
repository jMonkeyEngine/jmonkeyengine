package com.jme3.opengl;

import com.jme3.asset.AssetKey;
import com.jme3.asset.TextureKey;
import com.jme3.formats.Format;
import com.jme3.image.raster.ColorSpace;
import com.jme3.asset.ktx.KTXData;
import com.jme3.asset.ktx.KTXLoader;
import com.jme3.util.BufferUtils;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;

/**
 * Loads KTX and KTX2 textures with libktx into {@link GlImage OpenGL images}, with every mip level
 * of the file. Images are flipped if loaded with a {@link TextureKey} that
 * {@link TextureKey#isFlipY() flips them}.
 * <p>
 * 2D and 3D textures are held in one buffer. Cube maps and array textures are held in one buffer
 * per face or layer, to be used with a {@link GlTexture.Type#CubeMap cube map} or
 * {@link GlTexture.Type#TwoDimensionalArray array} texture. Cube map arrays are not supported.
 */
public class GlKTXLoader extends KTXLoader<GlImage> {

    @Override
    protected boolean isFlipY(AssetKey<?> key) {
        return key instanceof TextureKey && ((TextureKey) key).isFlipY();
    }

    @Override
    protected GlImage createImage(KTXData data) throws IOException {
        if (data.isCube() && data.getLayers() > 1) {
            throw new IOException("OpenGL images cannot hold cube map arrays.");
        }
        int levels = data.getMipLevels();
        int[] mipSizes = new int[levels];
        for (int level = 0; level < levels; level++) {
            mipSizes[level] = data.getImageSize(level);
        }
        ArrayList<ByteBuffer> buffers = new ArrayList<>(data.getImageCount());
        if (data.getImageCount() == 1) {
            // a single image is already ordered by mip level
            buffers.add(data.getData());
        } else {
            // GlImage keeps every mip level of a face or layer in its own buffer
            ByteBuffer texels = data.getData();
            for (int i = 0; i < data.getImageCount(); i++) {
                int size = 0;
                for (int s : mipSizes) {
                    size += s;
                }
                ByteBuffer image = BufferUtils.createByteBuffer(size);
                for (int level = 0; level < levels; level++) {
                    int pos = data.getLevelOffset(level) + i * mipSizes[level];
                    image.put(texels.position(pos).limit(pos + mipSizes[level]));
                }
                buffers.add(image.flip());
            }
        }
        Format format = data.getFormat();
        ColorSpace space = format.getSpace() == Format.Space.SRGB ? ColorSpace.sRGB : ColorSpace.Linear;
        return new GlImage(format, data.getWidth(), data.getHeight(), data.getDepth(), buffers,
                levels > 1 ? mipSizes : null, space);
    }

}
