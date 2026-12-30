package com.jme3.asset.webp;

import com.jme3.asset.AssetInfo;
import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetLoader;
import com.jme3.export.binary.ByteUtils;
import com.jme3.util.BufferUtils;
import com.jme3.formats.Format;
import org.ngengine.webp.decoder.DecodedWebP;
import org.ngengine.webp.decoder.WebPDecoder;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Loads WebP images. Decoding is shared; subclasses turn the decoded texels into an image of
 * their graphics API.
 * <p>
 * Images are decoded to {@link Format#RGBA8_SRGB}, or to {@link Format#RGBA8_UNorm} if the key
 * {@link #isSrgb asks} for linear data.
 *
 * @param <T> type of image loaded
 */
public abstract class WebpImageLoader<T> implements AssetLoader {

    private static final int CHANNELS = 4;

    /**
     * Loads an image from an {@link InputStream} with optional vertical flip.
     *
     * @param in     the input stream containing the encoded WebP data
     * @param flipY  {@code true} to flip the image vertically on load
     * @return the decoded image
     * @throws IOException if the stream cannot be read or the image cannot be decoded
     */
    public T load(InputStream in, boolean flipY) throws IOException {
        return load(ByteUtils.getByteContent(in), flipY, true);
    }

    /**
     * Loads an image from an {@link InputStream} with optional vertical flip.
     *
     * @param in     the input stream containing the encoded WebP data
     * @param flipY  {@code true} to flip the image vertically on load
     * @param srgb   {@code true} if the image holds sRGB encoded colors, {@code false} if it
     *               holds linear data
     * @return the decoded image
     * @throws IOException if the stream cannot be read or the image cannot be decoded
     */
    public T load(InputStream in, boolean flipY, boolean srgb) throws IOException {
        return load(ByteUtils.getByteContent(in), flipY, srgb);
    }

    /**
     * Loads an image from a byte array with optional vertical flip.
     *
     * @param data   the encoded WebP data
     * @param flipY  {@code true} to flip the image vertically on load
     * @return the decoded image
     * @throws IOException if the image cannot be decoded
     */
    public T load(byte[] data, boolean flipY) throws IOException {
        return load(data, flipY, true);
    }

    /**
     * Loads an image from a byte array with optional vertical flip.
     *
     * @param data   the encoded WebP data
     * @param flipY  {@code true} to flip the image vertically on load
     * @param srgb   {@code true} if the image holds sRGB encoded colors, {@code false} if it
     *               holds linear data
     * @return the decoded image
     * @throws IOException if the image cannot be decoded
     */
    public T load(byte[] data, boolean flipY, boolean srgb) throws IOException {
        DecodedWebP decoded;
        try {
            decoded = WebPDecoder.decode(data, BufferUtils::createByteBuffer);
        } catch (Exception e) {
            throw new IOException("Failed to decode WebP image", e);
        }
        int width = decoded.width;
        int height = decoded.height;
        ByteBuffer texels = decoded.rgba.duplicate();
        texels.position(0).limit(width * height * CHANNELS);
        if (flipY) {
            texels = flip(texels, width, height);
        }
        Format format = srgb ? Format.RGBA8_SRGB : Format.RGBA8_UNorm;
        return createImage(texels, width, height, format);
    }

    @Override
    public Object load(AssetInfo assetInfo) throws IOException {
        boolean flip = isFlipY(assetInfo.getKey());
        boolean srgb = isSrgb(assetInfo.getKey());
        try (InputStream is = assetInfo.openStream()) {
            return load(is, flip, srgb);
        }
    }

    /**
     * Tests whether a key asks for a vertical flip.
     *
     * @param key key the image is loaded with
     * @return true if the image is to be flipped vertically
     */
    protected abstract boolean isFlipY(AssetKey<?> key);

    /**
     * Tests whether a key's image is sRGB encoded.
     *
     * @param key key the image is loaded with
     * @return true if the image holds sRGB encoded colors (the default), false if it holds
     * linear data such as normals
     */
    protected boolean isSrgb(AssetKey<?> key) {
        return true;
    }

    /**
     * Creates the loaded image from its decoded texels.
     *
     * @param data   texels, tightly packed rows from the top, from position to limit
     * @param width  width in texels
     * @param height height in texels
     * @param format format of {@code data}
     * @return the loaded image
     * @throws IOException if the image cannot be created
     */
    protected abstract T createImage(ByteBuffer data, int width, int height, Format format) throws IOException;

    private static ByteBuffer flip(ByteBuffer texels, int width, int height) {
        int row = width * CHANNELS;
        ByteBuffer flipped = BufferUtils.createByteBuffer(row * height);
        ByteBuffer source = texels.duplicate();
        for (int y = height - 1; y >= 0; y--) {
            source.limit((y + 1) * row).position(y * row);
            flipped.put(source);
        }
        return flipped.flip();
    }

}
