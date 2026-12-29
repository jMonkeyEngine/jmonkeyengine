package com.jme3.image;

import com.jme3.formats.Format;
import com.jme3.image.raster.ImageRaster;

import java.nio.ByteBuffer;

/**
 * Texels of a 2D image in host memory, e.g. decoded by an image loader to be
 * {@link ImageUploader uploaded} or read with an {@link ImageRaster}.
 */
public class ImageData {

    private final ByteBuffer buffer;
    private final int width, height;
    private final Format format;

    /**
     * Creates image data.
     *
     * @param buffer texel data
     * @param width width in texels
     * @param height height in texels
     * @param format format of the data
     */
    public ImageData(ByteBuffer buffer, int width, int height, Format format) {
        this.buffer = buffer;
        this.width = width;
        this.height = height;
        this.format = format;
    }

    /**
     * Returns the buffer.
     *
     * @return buffer
     */
    public ByteBuffer getBuffer() {
        return buffer;
    }

    /**
     * Returns the width.
     *
     * @return width
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return height
     */
    public int getHeight() {
        return height;
    }

    /**
     * Returns the format.
     *
     * @return format
     */
    public Format getFormat() {
        return format;
    }

}
