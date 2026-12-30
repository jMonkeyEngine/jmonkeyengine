/*
 * Copyright (c) 2026 jMonkeyEngine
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
package com.jme3.texture.plugins;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jme3.texture.Image;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Tests for {@link HDRLoader}. */
@SuppressWarnings("deprecation")
class HDRLoaderTest {

    private static final int WIDTH = 8;
    private static final int HEIGHT = 1;

    @Test
    void allocatesOnlyBytesRequiredForRgb16fOutput() throws IOException {
        Image image = new HDRLoader().load(createRleImage(), false);

        assertEquals(Image.Format.RGB16F, image.getFormat());
        assertEquals(WIDTH * HEIGHT * 6, image.getData(0).capacity());
    }

    @Test
    void allocatesOnlyBytesRequiredForRgba8Output() throws IOException {
        Image image = new HDRLoader(true).load(createRleImage(), false);

        assertEquals(Image.Format.RGBA8, image.getFormat());
        assertEquals(WIDTH * HEIGHT * 4, image.getData(0).capacity());
    }

    private static ByteArrayInputStream createRleImage() throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        data.write(("#?RADIANCE\nFORMAT=32-bit_rle_rgbe\n\n-Y " + HEIGHT + " +X " + WIDTH + "\n")
                .getBytes(StandardCharsets.US_ASCII));
        data.write(new byte[]{2, 2, 0, WIDTH});
        // Encode each of the four RGBE channels as one literal run.
        for (int channel = 0; channel < 4; channel++) {
            data.write(WIDTH);
            for (int x = 0; x < WIDTH; x++) {
                data.write(0);
            }
        }
        return new ByteArrayInputStream(data.toByteArray());
    }
}
