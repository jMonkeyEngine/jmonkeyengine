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
package com.jme3.opengl;

import com.jme3.formats.Format;
import com.jme3.image.raster.ColorSpace;
import com.jme3.math.ColorRGBA;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests generating mip levels of, and scaling, OpenGL images on the host.
 */
public class GlMipMapGeneratorTest {

    private static final float EPSILON = 1e-3f;

    @Test
    @SuppressWarnings("deprecation")
    public void testGenerateMipMapsAfterResizeToPowerOf2() {
        ByteBuffer data = BufferUtils.createByteBuffer(3 * 5 * 4);
        for (int i = 0; i < data.capacity(); i++) {
            data.put((byte) i);
        }
        data.flip();

        GlImage image = new GlImage(Format.RGBA8_UNorm, 3, 5, data, ColorSpace.Linear);
        GlImage resized = GlMipMapGenerator.resizeToPowerOf2(image);

        GlMipMapGenerator.generateMipMaps(resized, true, false);

        assertEquals(4, resized.getWidth());
        assertEquals(8, resized.getHeight());
        assertTrue(resized.hasMipmaps());
        assertNotNull(resized.getData(0));
        assertNotNull(resized.getMipMapSizes());
        assertEquals(4, resized.getMipMapSizes().length);
    }

    @Test
    public void testGenerateMipMapsRejectsNullDataBuffer() {
        ArrayList<ByteBuffer> data = new ArrayList<>();
        data.add(null);
        GlImage image = new GlImage(Format.RGBA8_UNorm, 2, 2, 1, data, null, ColorSpace.Linear);

        assertThrows(IllegalArgumentException.class,
                () -> GlMipMapGenerator.generateMipMaps(image, true, false));
    }

    @Test
    public void testGenerateMipMapsPreservesDataOrder() {
        ByteBuffer data = BufferUtils.createByteBuffer(2 * 2 * 4).order(ByteOrder.BIG_ENDIAN);
        for (int i = 0; i < data.capacity(); i++) {
            data.put((byte) i);
        }
        data.flip();

        GlImage image = new GlImage(Format.RGBA8_UNorm, 2, 2, data, ColorSpace.Linear);
        GlMipMapGenerator.generateMipMaps(image, true, false);

        assertEquals(ByteOrder.BIG_ENDIAN, image.getData(0).order());
    }

    @Test
    public void testAreaFilterAveragesOddSizes() {
        // 3x1 -> 1x1 covers all three texels equally
        GlImage image = new GlImage(Format.R8_UNorm, 3, 1, bytes(0, 90, 255), ColorSpace.Linear);
        GlMipMapGenerator.generateMipMaps(image, false, false);

        assertArrayEquals(new int[] {3, 1}, image.getMipMapSizes());
        assertEquals((0 + 90 + 255) / 3f / 255f, GlRasters.create(image, 0, 1, false).getPixel(0, 0).r, 0.003f);
    }

    @Test
    public void testAlphaWeightingIgnoresTransparentColor() {
        // transparent red beside opaque blue
        GlImage image = new GlImage(Format.RGBA8_UNorm, 2, 1, bytes(255, 0, 0, 0, 0, 0, 255, 255), ColorSpace.Linear);
        GlMipMapGenerator.generateMipMaps(image, false, true);

        ColorRGBA c = GlRasters.create(image, 0, 1, false).getPixel(0, 0);
        assertEquals(0f, c.r, EPSILON);
        assertEquals(1f, c.b, EPSILON);
        assertEquals(0.5f, c.a, 0.003f);
    }

    @Test
    public void testSrgbIsAveragedInLinearSpace() {
        GlImage image = new GlImage(Format.RGBA8_SRGB, 2, 1, bytes(0, 0, 0, 255, 255, 255, 255, 255), ColorSpace.Linear);
        GlMipMapGenerator.generateMipMaps(image, true, false);

        // half of linear white, encoded with ColorRGBA's gamma of 2.2, is 186 of 255 (128 if averaged as stored)
        int stored = image.getData(0).get(image.getMipMapSizes()[0]) & 0xFF;
        assertEquals(186, stored, 1);
    }

    private static ByteBuffer bytes(int... values) {
        ByteBuffer b = BufferUtils.createByteBuffer(values.length);
        for (int v : values) {
            b.put((byte) v);
        }
        b.flip();
        return b;
    }

}
