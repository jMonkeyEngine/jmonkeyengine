package com.jme3.asset.stb;

import com.jme3.asset.AssetInfo;
import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetLoader;
import com.jme3.export.binary.ByteUtils;
import com.jme3.math.FastMath;
import com.jme3.util.BufferUtils;
import com.jme3.formats.Format;
import org.ngengine.stbimage.StbDecoder;
import org.ngengine.stbimage.StbImage;
import org.ngengine.stbimage.StbImageInfo;
import org.ngengine.stbimage.StbImageResult;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Loads images with stb_image (jpg, bmp, gif, png, tga, psd, hdr, ...). Decoding is shared;
 * subclasses turn the decoded texels into an image of their graphics API.
 * <p>
 * 8 bit images are decoded to {@link Format#R8_UNorm}, {@link Format#RG8_UNorm},
 * {@link Format#RGB8_SRGB} or {@link Format#RGBA8_SRGB}, by channel count, or to
 * {@link Format#RGB8_UNorm} or {@link Format#RGBA8_UNorm} if the key {@link #isSrgb asks} for
 * linear data. 16 bit and HDR images
 * are decoded to the half float format with the same channels, e.g. {@link Format#RGBA16_SFloat}.
 * Subclasses may {@link #outputChannels(int) widen} three channel images to four, for APIs that
 * cannot sample three channel formats.
 *
 * @param <T> type of image loaded
 */
public abstract class StbImageLoader<T> implements AssetLoader {

    private final StbImage stbImage = new StbImage(BufferUtils::createByteBuffer);

    /**
     * Creates a loader.
     */
    protected StbImageLoader() {
        stbImage.setConvertIphonePngToRgb(true);
        stbImage.setUnpremultiplyOnLoad(true);
    }

    /**
     * Loads an image from an {@link InputStream} with optional vertical flip.
     *
     * @param in     the input stream containing the encoded image data (e.g. PNG, JPEG)
     * @param flipY  {@code true} to flip the image vertically on load
     * @return the decoded image
     * @throws IOException if the stream cannot be read or the image format is unsupported
     */
    public T load(InputStream in, boolean flipY) throws IOException {
        return load(ByteUtils.getByteContent(in), flipY, true);
    }

    /**
     * Loads an image from an {@link InputStream} with optional vertical flip.
     *
     * @param in     the input stream containing the encoded image data (e.g. PNG, JPEG)
     * @param flipY  {@code true} to flip the image vertically on load
     * @param srgb   {@code true} if 8 bit color images hold sRGB encoded colors, {@code false} if
     *               they hold linear data
     * @return the decoded image
     * @throws IOException if the stream cannot be read or the image format is unsupported
     */
    public T load(InputStream in, boolean flipY, boolean srgb) throws IOException {
        return load(ByteUtils.getByteContent(in), flipY, srgb);
    }

    /**
     * Loads an image from a byte array with optional vertical flip.
     *
     * @param data   the raw encoded image data (e.g. PNG, JPEG)
     * @param flipY  {@code true} to flip the image vertically on load
     * @return the decoded image
     * @throws IOException if the image data cannot be decoded or the format is unsupported
     */
    public T load(byte[] data, boolean flipY) throws IOException {
        return load(data, flipY, true);
    }

    /**
     * Loads an image from a byte array with optional vertical flip.
     *
     * @param data   the raw encoded image data (e.g. PNG, JPEG)
     * @param flipY  {@code true} to flip the image vertically on load
     * @param srgb   {@code true} if 8 bit color images hold sRGB encoded colors, {@code false} if
     *               they hold linear data
     * @return the decoded image
     * @throws IOException if the image data cannot be decoded or the format is unsupported
     */
    public T load(byte[] data, boolean flipY, boolean srgb) throws IOException {
        StbDecoder decoder = stbImage.getDecoder(ByteBuffer.wrap(data), flipY);
        StbImageInfo info = decoder.info();
        // some decoders (e.g. TGA) report no channels until loaded; 0 loads the image's own count
        int desiredChannels = info.getChannels();

        StbImageResult result;
        if (info.isFloat()) {
            result = decoder.loadf(desiredChannels);
        } else if (info.is16Bit()) {
            result = decoder.load16(desiredChannels);
        } else {
            result = decoder.load(desiredChannels);
        }

        int channels = result.getRequestedChannels() != 0 ? result.getRequestedChannels() : result.getChannels();
        int outChannels = outputChannels(channels);
        assert outChannels == channels || (channels == 3 && outChannels == 4)
                : "Only three channel images may be widened, to four channels.";
        boolean highPrecision = result.is16Bit() || result.isFloat();
        Format format = selectFormat(outChannels, highPrecision, srgb);
        ByteBuffer texels = convert(result, channels, outChannels, format);
        return createImage(texels, result.getWidth(), result.getHeight(), format);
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
     * Gets the channel count to store images of {@code channels} channels with. Three channel
     * images may be widened to four, with opaque alpha; other counts must be returned unchanged.
     *
     * @param channels channels of the decoded image, 1 to 4
     * @return {@code channels}, or 4 if {@code channels} is 3 and the image is to be widened
     */
    protected int outputChannels(int channels) {
        return channels;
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
     * @return true if 8 bit color images hold sRGB encoded colors (the default), false if they
     * hold linear data such as normals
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

    /**
     * Maps a channel count and precision to the format images are stored in.
     *
     * @param channels      number of channels (1–4)
     * @param highPrecision {@code true} for 16 bit or floating point source data
     * @return the matching format
     * @throws IOException if {@code channels} is outside the supported range
     */
    protected static Format selectFormat(int channels, boolean highPrecision) throws IOException {
        return selectFormat(channels, highPrecision, true);
    }

    /**
     * Maps a channel count, precision and color space to the format images are stored in.
     *
     * @param channels      number of channels (1–4)
     * @param highPrecision {@code true} for 16 bit or floating point source data
     * @param srgb          {@code true} to store 8 bit color images in sRGB formats, {@code false}
     *                      for UNorm formats
     * @return the matching format
     * @throws IOException if {@code channels} is outside the supported range
     */
    protected static Format selectFormat(int channels, boolean highPrecision, boolean srgb) throws IOException {
        if (highPrecision) {
            switch (channels) {
                case 1: return Format.R16_SFloat;
                case 2: return Format.RG16_SFloat;
                case 3: return Format.RGB16_SFloat;
                case 4: return Format.RGBA16_SFloat;
            }
        } else {
            switch (channels) {
                case 1: return Format.R8_UNorm;
                case 2: return Format.RG8_UNorm;
                case 3: return srgb ? Format.RGB8_SRGB : Format.RGB8_UNorm;
                case 4: return srgb ? Format.RGBA8_SRGB : Format.RGBA8_UNorm;
            }
        }
        throw new IOException("Unsupported number of channels: " + channels);
    }

    private static ByteBuffer convert(StbImageResult result, int channels, int outChannels, Format format) {
        int texels = result.getWidth() * result.getHeight();
        ByteBuffer out = BufferUtils.createByteBuffer(format.getBytes() * texels);
        // duplicate() resets the byte order, which 16 bit and float samples are read in
        ByteBuffer source = result.getData().duplicate().order(result.getData().order());
        source.position(0).limit(result.getDataSize());
        boolean is16Bit = result.is16Bit(), isFloat = result.isFloat();

        if (!is16Bit && !isFloat) {
            if (channels == outChannels) {
                out.put(source);
            } else {
                for (int i = 0; i < texels; i++) {
                    out.put(source.get()).put(source.get()).put(source.get()).put((byte) 0xFF);
                }
            }
            return out.flip();
        }

        for (int i = 0; i < texels; i++) {
            for (int c = 0; c < channels; c++) {
                float value = is16Bit ? (source.getShort() & 0xFFFF) / 65535f : source.getFloat();
                out.putShort(FastMath.convertFloatToHalf(value));
            }
            if (outChannels != channels) {
                out.putShort(FastMath.convertFloatToHalf(1f));
            }
        }
        return out.flip();
    }

}
