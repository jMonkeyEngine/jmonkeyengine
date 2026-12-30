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
package com.jme3.renderer.opengl;

import com.jme3.renderer.Caps;
import com.jme3.texture.Image;
import com.jme3.texture.image.ColorSpace;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GLImageFormatsTest {

    @Test
    public void testGles3UsesCoreHalfFloatType() {
        EnumSet<Caps> caps = EnumSet.of(Caps.OpenGLES20, Caps.OpenGLES30,
                Caps.CoreProfile, Caps.FloatTexture, Caps.HalfFloatTexture);

        GLImageFormat[][] formats = GLImageFormats.getFormatsForCaps(caps);

        assertEquals(GLExt.GL_HALF_FLOAT_ARB,
                formats[0][Image.Format.R16F.ordinal()].dataType);
        assertEquals(GLExt.GL_HALF_FLOAT_ARB,
                formats[0][Image.Format.RGBA16F.ordinal()].dataType);
    }

    @Test
    public void testGles3ExposesByteOrderFormatsViaSwizzle() {
        EnumSet<Caps> caps = EnumSet.of(Caps.OpenGLES20, Caps.OpenGLES30,
                Caps.CoreProfile, Caps.Srgb);

        GLImageFormat[][] formats = GLImageFormats.getFormatsForCaps(caps);

        assertGles3SwizzledFormat(formats[0][Image.Format.BGR8.ordinal()],
                GL2.GL_RGB8, GL.GL_RGB, GL.GL_UNSIGNED_BYTE, true);
        assertGles3SwizzledFormat(formats[0][Image.Format.ARGB8.ordinal()],
                GLExt.GL_RGBA8, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, true);
        assertGles3SwizzledFormat(formats[0][Image.Format.BGRA8.ordinal()],
                GLExt.GL_RGBA8, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, true);
        assertGles3SwizzledFormat(formats[0][Image.Format.ABGR8.ordinal()],
                GLExt.GL_RGBA8, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, true);

        assertGles3SwizzledFormat(formats[1][Image.Format.BGR8.ordinal()],
                GLExt.GL_SRGB8_EXT, GL.GL_RGB, GL.GL_UNSIGNED_BYTE, false);
        assertGles3SwizzledFormat(formats[1][Image.Format.ARGB8.ordinal()],
                GLExt.GL_SRGB8_ALPHA8_EXT, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, true);
        assertGles3SwizzledFormat(formats[1][Image.Format.BGRA8.ordinal()],
                GLExt.GL_SRGB8_ALPHA8_EXT, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, true);
        assertGles3SwizzledFormat(formats[1][Image.Format.ABGR8.ordinal()],
                GLExt.GL_SRGB8_ALPHA8_EXT, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, true);
    }

    @Test
    public void testGles3LegacyAlphaUsesGlesInternalFormatWhenNoCoreProfile() {
        EnumSet<Caps> caps = EnumSet.of(Caps.OpenGLES20, Caps.OpenGLES30);

        GLImageFormat[][] formats = GLImageFormats.getFormatsForCaps(caps);

        assertEquals(GL.GL_ALPHA,
                formats[0][Image.Format.Alpha8.ordinal()].internalFormat);
        assertEquals(GL.GL_ALPHA,
                formats[0][Image.Format.Alpha8.ordinal()].format);
    }

    @Test
    public void testGles3CoreFormatsRemainMapped() {
        EnumSet<Caps> caps = EnumSet.of(Caps.OpenGLES20, Caps.OpenGLES30,
                Caps.CoreProfile, Caps.Srgb, Caps.FloatTexture,
                Caps.IntegerTexture, Caps.PackedFloatTexture,
                Caps.SharedExponentTexture, Caps.TextureCompressionETC2,
                Caps.Depth24, Caps.FloatDepthBuffer, Caps.PackedDepthStencilBuffer);

        GLImageFormat[][] formats = GLImageFormats.getFormatsForCaps(caps);

        assertNotNull(formats[0][Image.Format.RGB10A2.ordinal()]);
        assertNotNull(formats[0][Image.Format.RGB111110F.ordinal()]);
        assertNotNull(formats[0][Image.Format.RGB9E5.ordinal()]);
        assertNotNull(formats[0][Image.Format.RGBA8UI.ordinal()]);
        assertNotNull(formats[0][Image.Format.ETC2.ordinal()]);
        assertNotNull(formats[0][Image.Format.Depth32F.ordinal()]);
        assertNotNull(formats[0][Image.Format.Depth24Stencil8.ordinal()]);
    }

    @Test
    public void testWebGlLuminanceUploadsWithoutSwizzling() {
        List<ByteBuffer> uploads = new ArrayList<>();
        GL gl = (GL) Proxy.newProxyInstance(GL.class.getClassLoader(), new Class<?>[] {GL.class},
                (Object proxy, Method method, Object[] args) -> {
                    if (method.getName().equals("glTexImage2D")) {
                        ByteBuffer data = (ByteBuffer) args[8];
                        uploads.add(ByteBuffer.allocate(data.remaining()).put(data.duplicate()).flip());
                    }
                    return null;
                });
        TextureUtil util = new TextureUtil(gl, null, null);
        EnumSet<Caps> caps = EnumSet.of(Caps.OpenGLES20, Caps.OpenGLES30, Caps.CoreProfile,
                Caps.Srgb, Caps.FloatTexture, Caps.HalfFloatTexture);
        util.initialize(caps);
        assertTrue(util.getImageFormat(Image.Format.Luminance8, false).swizzleRequired);
        caps.add(Caps.WebGL);
        util.initialize(caps);
        assertFalse(util.getImageFormat(Image.Format.Luminance8, false).swizzleRequired);
        assertEquals(GL.GL_LUMINANCE, util.getImageFormat(Image.Format.Luminance8, false).format);
        assertEquals(GL.GL_LUMINANCE_ALPHA, util.getImageFormat(Image.Format.Luminance8Alpha8, false).format);
        assertEquals(GL.GL_ALPHA, util.getImageFormat(Image.Format.Alpha8, false).format);

        short half = 0x3800;
        short alpha = 0x3400;
        uploadPixel(util, Image.Format.Luminance16F, buffer(2).putShort(half));
        uploadPixel(util, Image.Format.Luminance16FAlpha16F, buffer(4).putShort(half).putShort(alpha));
        uploadPixel(util, Image.Format.Luminance32F, buffer(4).putFloat(0.25f));
        assertEquals(3, uploads.size());
        assertEquals(buffer(8).putShort(half).putShort(half).putShort(half).putShort((short) 0x3c00).flip(),
                uploads.get(0));
        assertEquals(buffer(8).putShort(half).putShort(half).putShort(half).putShort(alpha).flip(),
                uploads.get(1));
        assertEquals(buffer(16).putFloat(0.25f).putFloat(0.25f).putFloat(0.25f).putFloat(1f).flip(),
                uploads.get(2));
    }

    private static void uploadPixel(TextureUtil util, Image.Format format, ByteBuffer pixel) {
        assertFalse(util.getImageFormat(format, false).swizzleRequired);
        Image image = new Image(format, 1, 1, pixel.flip(), ColorSpace.Linear);
        util.uploadTexture(image, GL.GL_TEXTURE_2D, 0, true);
    }

    private static ByteBuffer buffer(int bytes) {
        return ByteBuffer.allocate(bytes).order(ByteOrder.nativeOrder());
    }

    @Test
    public void testDepthFormatsFollowExplicitCaps() {
        EnumSet<Caps> caps = EnumSet.of(Caps.OpenGLES20, Caps.OpenGLES30,
                Caps.CoreProfile);

        GLImageFormat[][] formats = GLImageFormats.getFormatsForCaps(caps);

        assertNull(formats[0][Image.Format.Depth24.ordinal()]);
        assertNull(formats[0][Image.Format.Depth32.ordinal()]);
        assertNull(formats[0][Image.Format.Depth32F.ordinal()]);
        assertNull(formats[0][Image.Format.Depth24Stencil8.ordinal()]);

        caps.add(Caps.Depth24);
        caps.add(Caps.FloatDepthBuffer);
        caps.add(Caps.PackedDepthStencilBuffer);
        formats = GLImageFormats.getFormatsForCaps(caps);

        assertNotNull(formats[0][Image.Format.Depth24.ordinal()]);
        assertNull(formats[0][Image.Format.Depth32.ordinal()]);
        assertNotNull(formats[0][Image.Format.Depth32F.ordinal()]);
        assertNotNull(formats[0][Image.Format.Depth24Stencil8.ordinal()]);

        caps.add(Caps.Depth32);
        formats = GLImageFormats.getFormatsForCaps(caps);

        assertNotNull(formats[0][Image.Format.Depth32.ordinal()]);
    }

    private static void assertGles3SwizzledFormat(GLImageFormat format, int internalFormat,
            int glFormat, int dataType, boolean colorRenderable) {
        assertNotNull(format);
        assertEquals(internalFormat, format.internalFormat);
        assertEquals(glFormat, format.format);
        assertEquals(dataType, format.dataType);
        assertEquals(colorRenderable, format.colorRenderable);
        assertTrue(format.swizzleRequired);
    }
}
