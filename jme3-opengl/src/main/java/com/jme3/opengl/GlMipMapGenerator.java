package com.jme3.opengl;

import com.jme3.formats.Format;
import com.jme3.image.raster.ColorSpace;
import com.jme3.image.raster.DefaultImageRaster;
import com.jme3.image.raster.ImageRaster;
import com.jme3.math.FastMath;
import com.jme3.util.BufferUtils;
import com.jme3.util.MipMapGenerator;

import java.nio.ByteBuffer;
import java.util.ArrayList;

/**
 * Generates mip levels of, and scales, {@link GlImage OpenGL images} that keep their texels on the
 * host, with the filtering of {@link MipMapGenerator}. Images on the device are handled by
 * {@link MipMapGenerator} itself.
 * <p>
 * The defaults suit color textures: filtering in linear space, weighted by alpha for sRGB images
 * with alpha. For normal maps, roughness, metallic, AO, height maps, or packed data maps, prefer
 * filtering without alpha weighting, from images that are not sRGB.
 */
public final class GlMipMapGenerator {

    private GlMipMapGenerator() {
    }

    /**
     * Scales the base level of a 2D image.
     *
     * The returned image keeps the same format and ColorSpace as the input.
     * Pixel format conversion is delegated to ImageRaster.
     *
     * For normal color textures, this method filters in linear space.
     *
     * @param inputImage image to scale
     * @param outputWidth width of the scaled image
     * @param outputHeight height of the scaled image
     * @return new scaled image
     */
    public static GlImage scaleImage(GlImage inputImage, int outputWidth, int outputHeight) {
        return scaleImage(inputImage, outputWidth, outputHeight, true, isSrgb(inputImage));
    }

    /**
     * Scales the base level of a 2D image.
     *
     * @param inputImage image to scale
     * @param outputWidth width of the scaled image
     * @param outputHeight height of the scaled image
     * @param convertToLinear if true, ImageRaster exposes pixels to this code in linear space
     * @param alphaWeighted   if true, RGB is filtered weighted by alpha to reduce transparent-edge halos
     * @return new scaled image
     */
    public static GlImage scaleImage(GlImage inputImage,
                                     int outputWidth,
                                     int outputHeight,
                                     boolean convertToLinear,
                                     boolean alphaWeighted) {
        if (outputWidth < 1 || outputHeight < 1) {
            throw new IllegalArgumentException("Output size must be at least 1x1");
        }
        validateImage(inputImage);
        Format format = inputImage.getFormat();
        ByteBuffer output = BufferUtils.createByteBuffer(levelSize(format, outputWidth, outputHeight))
                .order(inputImage.getData(0).order());
        ImageRaster in = GlRasters.create(inputImage, 0, 0, convertToLinear);
        ImageRaster out = new DefaultImageRaster(output, 0, format, outputWidth, outputHeight, convertToLinear,
                isSrgb(inputImage), null);
        MipMapGenerator.resample(in, out, alphaWeighted);
        return new GlImage(format, outputWidth, outputHeight, output, inputImage.getColorSpace());
    }

    /**
     * Scales an image to the nearest power of two in each dimension.
     *
     * @param original image to scale
     * @return new scaled image
     * @deprecated every graphics API the engine supports takes textures of any size
     */
    @Deprecated
    public static GlImage resizeToPowerOf2(GlImage original) {
        int potWidth = FastMath.nearestPowerOfTwo(original.getWidth());
        int potHeight = FastMath.nearestPowerOfTwo(original.getHeight());
        return scaleImage(original, potWidth, potHeight);
    }

    /**
     * Returns true if this image has host data in a format supported by this
     * mipmap generator.
     *
     * This generator works on 2D images and arrays of uncompressed color formats supported by
     * ImageRaster.
     *
     * @param image image to test
     * @return true if mipmaps can be generated for the image
     */
    public static boolean canGenerateMipmaps(GlImage image) {
        if (image == null
                || image.getWidth() < 1
                || image.getHeight() < 1
                || image.getDepth() > 1
                || !ImageRaster.isSupported(image.getFormat())
                || image.getData() == null
                || image.getData().isEmpty()) {
            return false;
        }
        int baseLevelSize = levelSize(image.getFormat(), image.getWidth(), image.getHeight());
        for (ByteBuffer data : image.getData()) {
            if (data == null || data.capacity() < baseLevelSize) {
                return false;
            }
        }
        return true;
    }

    /**
     * Generates a complete mip chain for the image.
     *
     * Default behavior is intended for normal color/albedo textures:
     * - filtering is done in linear space;
     * - sRGB images with alpha use alpha-weighted RGB filtering.
     *
     * For normal maps, roughness, metallic, AO, height maps, or packed data maps,
     * prefer generateMipMaps(image, true, false), assuming the image is not marked sRGB.
     *
     * @param image image to generate the mip chain of
     */
    public static void generateMipMaps(GlImage image) {
        generateMipMaps(image, true, MipMapGenerator.isDefaultAlphaWeighted(image.getFormat(), image.getColorSpace() == ColorSpace.sRGB));
    }

    /**
     * Generates a complete mip chain for every data buffer/slice in the image.
     *
     * @param image image to generate the mip chain of
     * @param convertToLinear if true, ImageRaster exposes pixels to this code in linear space
     * @param alphaWeighted   if true, RGB is filtered weighted by alpha
     */
    public static void generateMipMaps(GlImage image, boolean convertToLinear, boolean alphaWeighted) {
        validateImage(image);
        if (image.getDepth() > 1) {
            throw new UnsupportedOperationException("Mipmaps of 3D images cannot be generated on the host.");
        }
        int dataCount = image.getData().size();
        ArrayList<ByteBuffer> chains = new ArrayList<>(dataCount);
        int[] mipSizes = null;
        for (int dataIndex = 0; dataIndex < dataCount; dataIndex++) {
            ArrayList<ByteBuffer> levels = generateMipChainForSlice(image, dataIndex, convertToLinear, alphaWeighted);
            int totalSize = 0;
            mipSizes = new int[levels.size()];
            for (int i = 0; i < levels.size(); i++) {
                mipSizes[i] = levels.get(i).capacity();
                totalSize += mipSizes[i];
            }
            ByteBuffer combined = BufferUtils.createByteBuffer(totalSize).order(levels.get(0).order());
            for (ByteBuffer level : levels) {
                ByteBuffer duplicate = level.duplicate().order(level.order());
                duplicate.clear();
                combined.put(duplicate);
            }
            combined.flip();
            chains.add(combined);
        }
        for (int dataIndex = 0; dataIndex < chains.size(); dataIndex++) {
            image.setData(dataIndex, chains.get(dataIndex));
        }
        image.setMipMapSizes(mipSizes);
    }

    private static ArrayList<ByteBuffer> generateMipChainForSlice(GlImage image, int slice,
                                                                  boolean convertToLinear, boolean alphaWeighted) {
        Format format = image.getFormat();
        boolean srgb = isSrgb(image);
        int width = image.getWidth();
        int height = image.getHeight();
        ArrayList<ByteBuffer> levels = new ArrayList<>();
        ByteBuffer current = copyBaseLevel(image.getData(slice), levelSize(format, width, height));
        levels.add(current);
        while (width > 1 || height > 1) {
            int nextWidth = Math.max(1, width / 2);
            int nextHeight = Math.max(1, height / 2);
            ByteBuffer next = BufferUtils.createByteBuffer(levelSize(format, nextWidth, nextHeight)).order(current.order());
            ImageRaster src = new DefaultImageRaster(current, 0, format, width, height, convertToLinear, srgb, null);
            ImageRaster dst = new DefaultImageRaster(next, 0, format, nextWidth, nextHeight, convertToLinear, srgb, null);
            MipMapGenerator.areaResample(src, dst, alphaWeighted, !src.isFloatingPoint());
            levels.add(next);
            current = next;
            width = nextWidth;
            height = nextHeight;
        }
        return levels;
    }

    private static void validateImage(GlImage image) {
        if (image == null) {
            throw new IllegalArgumentException("Image cannot be null");
        }
        if (image.getWidth() < 1 || image.getHeight() < 1) {
            throw new IllegalArgumentException("Image size must be at least 1x1");
        }
        if (image.getData() == null || image.getData().isEmpty()) {
            throw new IllegalArgumentException("Image has no data buffers");
        }
        if (!ImageRaster.isSupported(image.getFormat())) {
            throw new UnsupportedOperationException(
                    "Host mipmap generation does not support the format " + image.getFormat());
        }
        int baseLevelSize = levelSize(image.getFormat(), image.getWidth(), image.getHeight());
        for (int dataIndex = 0; dataIndex < image.getData().size(); dataIndex++) {
            ByteBuffer data = image.getData(dataIndex);
            if (data == null) {
                throw new IllegalArgumentException("Image data buffer " + dataIndex + " is null");
            }
            if (data.capacity() < baseLevelSize) {
                throw new IllegalArgumentException(
                        "Image data buffer " + dataIndex + " is smaller than expected base level size. Data capacity="
                                + data.capacity()
                                + ", expected="
                                + baseLevelSize
                );
            }
        }
    }

    private static int levelSize(Format format, int width, int height) {
        long bytes = (long) width * (long) height * format.getBytes();
        if (bytes > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Image level is too large: " + width + "x" + height + " " + format);
        }
        return (int) bytes;
    }

    /**
     * If the input image already has mipmaps, its ByteBuffer may contain all levels.
     * For rebuilding mipmaps, we only want the base level.
     */
    private static ByteBuffer copyBaseLevel(ByteBuffer source, int baseLevelSize) {
        ByteBuffer duplicate = source.duplicate().order(source.order());
        duplicate.clear();
        duplicate.limit(baseLevelSize);
        ByteBuffer copy = BufferUtils.createByteBuffer(baseLevelSize).order(source.order());
        copy.put(duplicate);
        copy.flip();
        return copy;
    }

    private static boolean isSrgb(GlImage image) {
        return image.getColorSpace() == ColorSpace.sRGB || image.getFormat().getSpace() == Format.Space.SRGB;
    }

}
