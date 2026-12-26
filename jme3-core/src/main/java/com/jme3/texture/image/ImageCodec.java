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
import com.jme3.math.FastMath;
import com.jme3.vulkan.formats.Format;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;

/**
 * Reads and writes single texels of an uncompressed color {@link Format} in host memory, laid out
 * as the graphics APIs lay the format out in buffers: components in the order the format names
 * them, and packed formats as one word in the platform's native byte order.
 * <p>
 * Colors are exchanged as stored, with no color space conversion. Components a format lacks read
 * as 1; writing ignores them. Normalized components are clamped to [0, 1] when written.
 */
abstract class ImageCodec {

    private static final EnumMap<Format, ImageCodec> CODECS = new EnumMap<>(Format.class);
    private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

    static {
        // byte per component, unsigned normalized (sRGB is decoded by the raster, not here)
        CODECS.put(Format.RGBA8_UNorm, new ByteCodec(0, 1, 2, 3));
        CODECS.put(Format.RGBA8_SRGB, new ByteCodec(0, 1, 2, 3));
        CODECS.put(Format.RGB8_UNorm, new ByteCodec(0, 1, 2, -1));
        CODECS.put(Format.RGB8_SRGB, new ByteCodec(0, 1, 2, -1));
        CODECS.put(Format.RG8_UNorm, new ByteCodec(0, 1, -1, -1));
        CODECS.put(Format.R8_UNorm, new ByteCodec(0, -1, -1, -1));
        CODECS.put(Format.R8_SRGB, new ByteCodec(0, -1, -1, -1));
        CODECS.put(Format.BGR8_SRGB, new ByteCodec(2, 1, 0, -1));
        CODECS.put(Format.BGRA8_SRGB, new ByteCodec(2, 1, 0, 3));
        CODECS.put(Format.BGRA8_UNorm, new ByteCodec(2, 1, 0, 3));

        // packed words: bit offset and width of red, green, blue and alpha
        CODECS.put(Format.ABGR8_SRGB_Pack32, new PackedCodec(4, 0, 8, 8, 8, 16, 8, 24, 8));
        CODECS.put(Format.RGB565_UNorm_Pack16, new PackedCodec(2, 11, 5, 5, 6, 0, 5, 0, 0));
        CODECS.put(Format.RGB5A1_UNorm_Pack16, new PackedCodec(2, 11, 5, 6, 5, 1, 5, 0, 1));

        // floating point
        CODECS.put(Format.RGBA32_SFloat, new FloatCodec(4, 4));
        CODECS.put(Format.RGB32_SFloat, new FloatCodec(4, 3));
        CODECS.put(Format.RG32_SFloat, new FloatCodec(4, 2));
        CODECS.put(Format.R32_SFloat, new FloatCodec(4, 1));
        CODECS.put(Format.RGBA16_SFloat, new FloatCodec(2, 4));
        CODECS.put(Format.RGB16_SFloat, new FloatCodec(2, 3));
        CODECS.put(Format.RG16_SFloat, new FloatCodec(2, 2));
        CODECS.put(Format.R16_SFloat, new FloatCodec(2, 1));
    }

    protected final int bytes;

    protected ImageCodec(int bytes) {
        this.bytes = bytes;
    }

    /**
     * @return bytes each texel takes
     */
    int getBytes() {
        return bytes;
    }

    /**
     * @return true if the format stores floating point components, which are not clamped
     */
    abstract boolean isFloat();

    /**
     * @return true if the format has an alpha component
     */
    abstract boolean hasAlpha();

    /**
     * Reads the texel at {@code offset} bytes into {@code buf}, ignoring its position.
     */
    abstract void read(ByteBuffer buf, int offset, ColorRGBA store);

    /**
     * Writes {@code color} to the texel at {@code offset} bytes into {@code buf}, ignoring its
     * position.
     */
    abstract void write(ByteBuffer buf, int offset, ColorRGBA color);

    /**
     * Looks up the codec of {@code format}.
     *
     * @param format format to decode
     * @return the codec
     * @throws UnsupportedOperationException if the format is not supported
     */
    static ImageCodec lookup(Format format) {
        ImageCodec codec = CODECS.get(format);
        if (codec == null) {
            throw new UnsupportedOperationException("The format " + format + " is not supported");
        }
        return codec;
    }

    static boolean isSupported(Format format) {
        return format != null && CODECS.containsKey(format);
    }

    private static float clamp01(float v) {
        return v <= 0f ? 0f : (v >= 1f ? 1f : v);
    }

    private static float component(ColorRGBA c, int i) {
        switch (i) {
            case 0: return c.r;
            case 1: return c.g;
            case 2: return c.b;
            default: return c.a;
        }
    }

    /**
     * One unsigned normalized byte per component, at fixed byte offsets.
     */
    private static final class ByteCodec extends ImageCodec {

        // byte offset of red, green, blue and alpha, or -1 if absent
        private final int[] offsets;

        ByteCodec(int r, int g, int b, int a) {
            super(Math.max(Math.max(r, g), Math.max(b, a)) + 1);
            offsets = new int[] {r, g, b, a};
        }

        @Override
        boolean isFloat() {
            return false;
        }

        @Override
        boolean hasAlpha() {
            return offsets[3] >= 0;
        }

        @Override
        void read(ByteBuffer buf, int offset, ColorRGBA store) {
            store.set(get(buf, offset, 0), get(buf, offset, 1), get(buf, offset, 2), get(buf, offset, 3));
        }

        private float get(ByteBuffer buf, int offset, int c) {
            int o = offsets[c];
            return o < 0 ? 1f : (buf.get(offset + o) & 0xFF) / 255f;
        }

        @Override
        void write(ByteBuffer buf, int offset, ColorRGBA color) {
            for (int c = 0; c < 4; c++) {
                int o = offsets[c];
                if (o >= 0) {
                    buf.put(offset + o, (byte)(int)(clamp01(component(color, c)) * 255f + 0.5f));
                }
            }
        }

    }

    /**
     * Unsigned normalized components packed into a 16 or 32 bit word in native byte order.
     */
    private static final class PackedCodec extends ImageCodec {

        // bit offset and width of red, green, blue and alpha; a width of 0 is absent
        private final int[] shift = new int[4], width = new int[4];

        PackedCodec(int bytes, int rShift, int rBits, int gShift, int gBits,
                    int bShift, int bBits, int aShift, int aBits) {
            super(bytes);
            shift[0] = rShift; width[0] = rBits;
            shift[1] = gShift; width[1] = gBits;
            shift[2] = bShift; width[2] = bBits;
            shift[3] = aShift; width[3] = aBits;
        }

        @Override
        boolean isFloat() {
            return false;
        }

        @Override
        boolean hasAlpha() {
            return width[3] > 0;
        }

        private long word(ByteBuffer buf, int offset) {
            long w = 0;
            for (int i = 0; i < bytes; i++) {
                long b = buf.get(offset + i) & 0xFFL;
                w |= LITTLE_ENDIAN ? b << (8 * i) : b << (8 * (bytes - 1 - i));
            }
            return w;
        }

        private void putWord(ByteBuffer buf, int offset, long w) {
            for (int i = 0; i < bytes; i++) {
                int s = LITTLE_ENDIAN ? 8 * i : 8 * (bytes - 1 - i);
                buf.put(offset + i, (byte)(w >>> s));
            }
        }

        @Override
        void read(ByteBuffer buf, int offset, ColorRGBA store) {
            long w = word(buf, offset);
            store.set(get(w, 0), get(w, 1), get(w, 2), get(w, 3));
        }

        private float get(long w, int c) {
            if (width[c] == 0) {
                return 1f;
            }
            long max = (1L << width[c]) - 1;
            return ((w >>> shift[c]) & max) / (float)max;
        }

        @Override
        void write(ByteBuffer buf, int offset, ColorRGBA color) {
            long w = 0;
            for (int c = 0; c < 4; c++) {
                if (width[c] > 0) {
                    long max = (1L << width[c]) - 1;
                    w |= ((long)(clamp01(component(color, c)) * max + 0.5f) & max) << shift[c];
                }
            }
            putWord(buf, offset, w);
        }

    }

    /**
     * Consecutive 16 or 32 bit floating point components in native byte order.
     */
    private static final class FloatCodec extends ImageCodec {

        private final int componentBytes, components;

        FloatCodec(int componentBytes, int components) {
            super(componentBytes * components);
            this.componentBytes = componentBytes;
            this.components = components;
        }

        @Override
        boolean isFloat() {
            return true;
        }

        @Override
        boolean hasAlpha() {
            return components == 4;
        }

        @Override
        void read(ByteBuffer buf, int offset, ColorRGBA store) {
            store.set(get(buf, offset, 0), get(buf, offset, 1), get(buf, offset, 2), get(buf, offset, 3));
        }

        private float get(ByteBuffer buf, int offset, int c) {
            if (c >= components) {
                return 1f;
            }
            ByteBuffer b = buf.order() == ByteOrder.nativeOrder() ? buf : buf.duplicate().order(ByteOrder.nativeOrder());
            int o = offset + c * componentBytes;
            return componentBytes == 4 ? b.getFloat(o) : FastMath.convertHalfToFloat(b.getShort(o));
        }

        @Override
        void write(ByteBuffer buf, int offset, ColorRGBA color) {
            ByteBuffer b = buf.order() == ByteOrder.nativeOrder() ? buf : buf.duplicate().order(ByteOrder.nativeOrder());
            for (int c = 0; c < components; c++) {
                int o = offset + c * componentBytes;
                float v = component(color, c);
                if (componentBytes == 4) {
                    b.putFloat(o, v);
                } else {
                    b.putShort(o, FastMath.convertFloatToHalf(v));
                }
            }
        }

    }

}
