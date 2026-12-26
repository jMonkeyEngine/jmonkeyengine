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
import com.jme3.vulkan.formats.Format;

import java.nio.ByteBuffer;

/**
 * An {@link ImageRaster} over one 2D slice of tightly packed texels in host memory: a layer of an
 * image, or a depth slice of a 3D image, at one mip level.
 */
public class DefaultImageRaster implements ImageRaster {

    private final ByteBuffer buffer;
    private final int offset;
    private final Format format;
    private final ImageCodec codec;
    private final int width;
    private final int height;
    private final boolean convertToLinear;
    private final Runnable onWrite;

    /**
     * Creates a raster over {@code width} by {@code height} texels of {@code format}, starting
     * {@code offset} bytes into {@code buffer}, row after row with no padding.
     *
     * @param buffer memory holding the texels; its position and limit are ignored
     * @param offset byte offset of the first texel in {@code buffer}
     * @param format format of the texels
     * @param width width in texels
     * @param height height in texels
     * @param convertToLinear true to exchange colors in linear space, converting from and to sRGB
     *                        if the texels are sRGB encoded; false to exchange them as stored
     * @param srgb true if the texels are sRGB encoded, whether or not {@code format} says so
     * @param onWrite run after each {@link #setPixel write}, e.g. to mark the image changed, or
     *                null
     * @throws UnsupportedOperationException if {@code format} is not
     *                                       {@link ImageRaster#isSupported(Format) supported}
     * @throws IllegalArgumentException if the texels do not fit in {@code buffer}
     */
    public DefaultImageRaster(ByteBuffer buffer, int offset, Format format, int width, int height,
                              boolean convertToLinear, boolean srgb, Runnable onWrite) {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Raster size must be at least 1x1: " + width + "x" + height);
        }
        this.codec = ImageCodec.lookup(format);
        long end = offset + (long)width * height * codec.getBytes();
        if (buffer == null || offset < 0 || end > buffer.capacity()) {
            throw new IllegalArgumentException("A " + width + "x" + height + " " + format + " raster at offset "
                    + offset + " does not fit in " + (buffer == null ? "no buffer" : buffer.capacity() + " bytes") + ".");
        }
        this.buffer = buffer;
        this.offset = offset;
        this.format = format;
        this.width = width;
        this.height = height;
        // conversion is only needed if the texels are sRGB encoded
        this.convertToLinear = convertToLinear && (srgb || format.getSpace() == Format.Space.SRGB);
        this.onWrite = onWrite;
    }

    private int texel(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw new IllegalArgumentException("x and y must be inside the image dimensions:"
                    + x + ", " + y + " in:" + width + ", " + height);
        }
        return offset + (y * width + x) * codec.getBytes();
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public Format getFormat() {
        return format;
    }

    @Override
    public boolean hasAlpha() {
        return codec.hasAlpha();
    }

    @Override
    public boolean isFloatingPoint() {
        return codec.isFloat();
    }

    @Override
    public void setPixel(int x, int y, ColorRGBA color) {
        int t = texel(x, y);
        if (convertToLinear) {
            // the color is linear and the texels are sRGB encoded
            color = color.getAsSrgb();
        }
        codec.write(buffer, t, color);
        if (onWrite != null) {
            onWrite.run();
        }
    }

    @Override
    public ColorRGBA getPixel(int x, int y, ColorRGBA store) {
        int t = texel(x, y);
        if (store == null) {
            store = new ColorRGBA();
        }
        codec.read(buffer, t, store);
        if (convertToLinear) {
            // the texels are sRGB encoded and the color is to be linear
            store.setAsSrgb(store.r, store.g, store.b, store.a);
        }
        return store;
    }

}
