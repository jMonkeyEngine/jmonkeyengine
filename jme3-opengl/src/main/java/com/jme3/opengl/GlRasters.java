package com.jme3.opengl;

import com.jme3.image.raster.ColorSpace;
import com.jme3.image.raster.DefaultImageRaster;
import com.jme3.image.raster.ImageRaster;

import java.nio.ByteBuffer;

/**
 * Creates {@link ImageRaster rasters} reading and writing the host data of {@link GlImage OpenGL
 * images}. Writing through a raster marks its image as needing an update.
 *
 * Usage example:<br>
 * <code>
 * GlImage myImage = ...
 * ImageRaster raster = GlRasters.create(myImage);
 * raster.setPixel(1, 5, ColorRGBA.Green);
 * System.out.println(raster.getPixel(1, 5)); // Will print [0.0, 1.0, 0.0, 1.0].
 * </code>
 */
public final class GlRasters {

    private GlRasters() {
    }

    /**
     * Create new reader / writer of the host data of an OpenGL image. Writing marks the image as
     * needing an update.
     *
     * @param image The image to read / write to.
     * @param slice Which slice to use. Only applies to 3D images, 2D image
     * arrays or cubemaps.
     * @param mipMapLevel The mipmap level to read / write to. To access levels
     * other than 0, the image must have
     * {@link GlImage#setMipMapSizes(int[]) mipmap sizes} set.
     * @param convertToLinear If true, the application expects read or written
     * colors to be in linear color space (<code>ImageRaster</code> will
     * automatically perform a conversion as needed). If false, the application expects
     * colors to be in the image's native {@link GlImage#getColorSpace() color space}.
     * @return An ImageRaster to read / write to the image.
     */
    public static ImageRaster create(GlImage image, int slice, int mipMapLevel, boolean convertToLinear) {
        int[] mipMapSizes = image.getMipMapSizes();
        int availableMips = mipMapSizes != null ? mipMapSizes.length : 1;
        if (mipMapLevel < 0 || mipMapLevel >= availableMips) {
            throw new IllegalStateException("Cannot create image raster for mipmap level #" + mipMapLevel + ". "
                    + "Image only has " + availableMips + " mipmap levels.");
        }
        int width = Math.max(1, image.getWidth() >> mipMapLevel);
        int height = Math.max(1, image.getHeight() >> mipMapLevel);
        int offset = 0;
        for (int i = 0; i < mipMapLevel; i++) {
            offset += mipMapSizes[i];
        }
        ByteBuffer data;
        if (image.getDepth() > 1 && image.getData().size() == 1) {
            // a 3D image keeps every slice of a level in one buffer
            data = image.getData(0);
            offset += width * height * image.getFormat().getBytes() * slice;
        } else {
            data = image.getData(slice);
        }
        return new DefaultImageRaster(data, offset, image.getFormat(), width, height, convertToLinear,
                image.getColorSpace() == ColorSpace.sRGB, image::setUpdateNeeded);
    }

    /**
     * Create new reader / writer of mip level 0 of the host data of an OpenGL image.
     *
     * @param image The image to read / write to.
     * @param slice Which slice to use. Only applies to 3D images, 2D image
     * arrays or cubemaps.
     * @return An ImageRaster to read / write to the image.
     */
    public static ImageRaster create(GlImage image, int slice) {
        return create(image, slice, 0, false);
    }

    /**
     * Create new reader / writer of the host data of a 2D OpenGL image.
     *
     * @param image The image to read / write to.
     * @return An ImageRaster to read / write to the image.
     */
    public static ImageRaster create(GlImage image) {
        if (image.getData().size() > 1) {
            throw new IllegalStateException("Use constructor that takes slices argument to read from multislice image");
        }
        return create(image, 0, 0, false);
    }

}
