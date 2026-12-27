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

    public ImageData(ByteBuffer buffer, int width, int height, Format format) {
        this.buffer = buffer;
        this.width = width;
        this.height = height;
        this.format = format;
    }

    public ByteBuffer getBuffer() {
        return buffer;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Format getFormat() {
        return format;
    }

}
