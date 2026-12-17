/*
 * Copyright (c) 2009-2026 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.texture.image;

import com.jme3.math.ColorRGBA;
import com.jme3.texture.GlImage;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.VulkanImageLoader;

import java.nio.ByteBuffer;

/**
 * Utility class for reading and writing the texels of images.
 * <br>
 * Allows directly manipulating pixels of the image by writing and
 * reading {@link ColorRGBA colors} at any coordinate, without
 * regard to the underlying {@link Format format} of the image.
 * NOTE: compressed, depth, stencil and integer formats are <strong>not supported</strong>.
 * <p>
 * Rasters work on texels in host memory, for every graphics API:
 * <ul>
 * <li>{@link #create(GlImage) OpenGL images} keep their texels in host memory, which their
 * rasters read and write directly;</li>
 * <li>images loaded into host memory by {@link VulkanImageLoader} are read and written
 * {@link #create(VulkanImageLoader.ImageData, boolean) directly too};</li>
 * <li>images on the device, of any engine, are copied to and from host memory by an
 * {@link ImageStaging}, whose rasters read and write the copy.</li>
 * </ul>
 * <p>
 * If direct manipulations are done to the image, such as replacing
 * the image data, or changing the width, height, or format, then
 * all current instances of <code>ImageRaster</code> become invalid, and
 * new instances must be created in order to properly access
 * the image data.
 *
 * Usage example:<br>
 * <code>
 * GlImage myImage = ...
 * ImageRaster raster = ImageRaster.create(myImage);
 * raster.setPixel(1, 5, ColorRGBA.Green);
 * System.out.println(raster.getPixel(1, 5)); // Will print [0.0, 1.0, 0.0, 1.0].
 * </code>
 *
 * @author Kirill Vainer
 */
public interface ImageRaster {

    /**
     * Tests whether {@link ImageRaster} can read and write pixels for the
     * specified image format: uncompressed color formats with normalized or floating point
     * components.
     *
     * @param format the image format to test
     * @return true if ImageRaster supports the format
     */
    static boolean isSupported(Format format) {
        return ImageCodec.isSupported(format);
    }

    /**
     * Tests whether a format {@link #isSupported(Format) rasters support} has an alpha component.
     *
     * @param format the image format to test
     * @return true if the format has alpha
     * @throws UnsupportedOperationException if rasters do not support the format
     */
    static boolean hasAlpha(Format format) {
        return ImageCodec.lookup(format).hasAlpha();
    }

    /**
     * Creates a reader / writer of tightly packed texels in host memory.
     *
     * @param data memory holding the texels, starting at its position
     * @param format format of the texels
     * @param width width in texels
     * @param height height in texels
     * @param convertToLinear If true, the application expects read or written colors to be in
     * linear color space, converted from and to sRGB if {@code format} is sRGB encoded.
     * @return An ImageRaster to read / write the texels.
     */
    static ImageRaster create(ByteBuffer data, Format format, int width, int height, boolean convertToLinear) {
        return new DefaultImageRaster(data, data.position(), format, width, height, convertToLinear, false, null);
    }

    /**
     * Creates a reader / writer of an image loaded into host memory by {@link VulkanImageLoader}.
     *
     * @param image The image to read / write to.
     * @param convertToLinear If true, the application expects read or written colors to be in
     * linear color space.
     * @return An ImageRaster to read / write to the image.
     */
    static ImageRaster create(VulkanImageLoader.ImageData image, boolean convertToLinear) {
        return new DefaultImageRaster(image.getBuffer(), 0, image.getFormat(), image.getWidth(), image.getHeight(),
                convertToLinear, false, null);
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
    static ImageRaster create(GlImage image, int slice, int mipMapLevel, boolean convertToLinear) {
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
            offset += width * height * ImageCodec.lookup(image.getFormat()).getBytes() * slice;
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
    static ImageRaster create(GlImage image, int slice) {
        return create(image, slice, 0, false);
    }

    /**
     * Create new reader / writer of the host data of a 2D OpenGL image.
     *
     * @param image The image to read / write to.
     * @return An ImageRaster to read / write to the image.
     */
    static ImageRaster create(GlImage image) {
        if (image.getData().size() > 1) {
            throw new IllegalStateException("Use constructor that takes slices argument to read from multislice image");
        }
        return create(image, 0, 0, false);
    }

    /**
     * @return the format of the underlying texels
     */
    Format getFormat();

    /**
     * @return true if the format has an alpha component
     */
    boolean hasAlpha();

    /**
     * @return true if the format stores floating point components, which are not clamped to
     * [0, 1] when written
     */
    boolean isFloatingPoint();

    /**
     * Returns the pixel width of the underlying image.
     *
     * @return the pixel width of the underlying image.
     */
    int getWidth();

    /**
     * Returns the pixel height of the underlying image.
     *
     * @return the pixel height of the underlying image.
     */
    int getHeight();

    /**
     * Sets the pixel at the given coordinate to the given color.
     * <p>
     * For normalized formats (those not ending in "SFloat"), the
     * color is first clamped to 0.0 - 1.0 before converting it to
     * an integer to avoid overflow. For floating point formats,
     * components are stored as given.
     * <p>
     * If the image lacks some components (such
     * as alpha, or any of the color components), then these components
     * will be ignored.
     * <p>
     * Rasters of {@link GlImage OpenGL images} mark the image as requiring an
     * update after writing, so the next time it is used for rendering, all pixel
     * changes are reflected. Rasters of {@link ImageStaging staged device images}
     * take effect when the staging is uploaded.
     *
     * @param x The x coordinate, from 0 to width - 1.
     * @param y The y coordinate, from 0 to height - 1.
     * @param color The color to write.
     * @throws IllegalArgumentException If x or y are outside the image dimensions.
     */
    void setPixel(int x, int y, ColorRGBA color);

    /**
     * Retrieve the color at the given coordinate.
     * <p>
     * Any components that are not defined in the image format
     * will be set to 1.0 in the returned color. For example,
     * reading from an {@link Format#R8_UNorm} format will
     * return a ColorRGBA with the G, B and A components set to 1.0, and
     * the R component set to the red in the image.
     * <p>
     * Normalized formats are converted to the range 0.0 - 1.0, based
     * on the maximum possible integer value that can be represented
     * by the number of bits the component has.
     * For example, the red component of {@link Format#RGB5A1_UNorm_Pack16} can
     * contain the integer values 0 - 31, a conversion to floating point
     * is done by diving the integer value by 31 (done with floating point
     * precision).
     *
     * @param x The x coordinate, from 0 to width - 1.
     * @param y The y coordinate, from 0 to height - 1.
     * @param store Storage location for the read color, if <code>null</code>,
     * then a new ColorRGBA is created and returned with the read color.
     * @return The store parameter, if it is null, then a new ColorRGBA
     * with the read color.
     * @throws IllegalArgumentException If x or y are outside the image dimensions.
     */
    ColorRGBA getPixel(int x, int y, ColorRGBA store);

    /**
     * Retrieve the color at the given coordinate.
     * <p>
     * Convenience method that does not take a store argument. Equivalent
     * to calling getPixel(x, y, null).
     * See {@link #getPixel(int, int, com.jme3.math.ColorRGBA) } for
     * more information.
     *
     * @param x The x coordinate, from 0 to width - 1.
     * @param y The y coordinate, from 0 to height - 1.
     * @return A new ColorRGBA with the read color.
     * @throws IllegalArgumentException If x or y are outside the image dimensions
     */
    default ColorRGBA getPixel(int x, int y) {
        return getPixel(x, y, null);
    }
}
