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
package com.jme3.util;

import com.jme3.math.ColorRGBA;
import com.jme3.math.IntVector;
import com.jme3.texture.GlImage;
import com.jme3.texture.image.ColorSpace;
import com.jme3.texture.image.ImageRaster;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.BufferImageCopy;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.util.Flag;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MipMapGeneratorTest {

    private static final float EPSILON = 1e-3f;

    /*---------------------------*\
    | OPENGL IMAGES ON THE HOST   |
    \*---------------------------*/

    @Test
    @SuppressWarnings("deprecation")
    public void testGenerateMipMapsAfterResizeToPowerOf2() {
        ByteBuffer data = BufferUtils.createByteBuffer(3 * 5 * 4);
        for (int i = 0; i < data.capacity(); i++) {
            data.put((byte) i);
        }
        data.flip();

        GlImage image = new GlImage(Format.RGBA8_UNorm, 3, 5, data, ColorSpace.Linear);
        GlImage resized = MipMapGenerator.resizeToPowerOf2(image);

        MipMapGenerator.generateMipMaps(resized, true, false);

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
                () -> MipMapGenerator.generateMipMaps(image, true, false));
    }

    @Test
    public void testGenerateMipMapsPreservesDataOrder() {
        ByteBuffer data = BufferUtils.createByteBuffer(2 * 2 * 4).order(ByteOrder.BIG_ENDIAN);
        for (int i = 0; i < data.capacity(); i++) {
            data.put((byte) i);
        }
        data.flip();

        GlImage image = new GlImage(Format.RGBA8_UNorm, 2, 2, data, ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(image, true, false);

        assertEquals(ByteOrder.BIG_ENDIAN, image.getData(0).order());
    }

    @Test
    public void testAreaFilterAveragesOddSizes() {
        // 3x1 -> 1x1 covers all three texels equally
        GlImage image = new GlImage(Format.R8_UNorm, 3, 1, bytes(0, 90, 255), ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(image, false, false);

        assertArrayEquals(new int[] {3, 1}, image.getMipMapSizes());
        assertEquals((0 + 90 + 255) / 3f / 255f, ImageRaster.create(image, 0, 1, false).getPixel(0, 0).r, 0.003f);
    }

    @Test
    public void testAlphaWeightingIgnoresTransparentColor() {
        // transparent red beside opaque blue
        GlImage image = new GlImage(Format.RGBA8_UNorm, 2, 1, bytes(255, 0, 0, 0, 0, 0, 255, 255), ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(image, false, true);

        ColorRGBA c = ImageRaster.create(image, 0, 1, false).getPixel(0, 0);
        assertEquals(0f, c.r, EPSILON);
        assertEquals(1f, c.b, EPSILON);
        assertEquals(0.5f, c.a, 0.003f);
    }

    @Test
    public void testSrgbIsAveragedInLinearSpace() {
        GlImage image = new GlImage(Format.RGBA8_SRGB, 2, 1, bytes(0, 0, 0, 255, 255, 255, 255, 255), ColorSpace.Linear);
        MipMapGenerator.generateMipMaps(image, true, false);

        // half of linear white, encoded with ColorRGBA's gamma of 2.2, is 186 of 255 (128 if averaged as stored)
        int stored = image.getData(0).get(image.getMipMapSizes()[0]) & 0xFF;
        assertEquals(186, stored, 1);
    }

    /*-------------*\
    | RASTER CODECS |
    \*-------------*/

    @Test
    public void testPackedFormatsUseNativeWords() {
        ByteBuffer abgr = BufferUtils.createByteBuffer(4).order(ByteOrder.nativeOrder());
        abgr.putInt(0, 0x40302010); // a=0x40 b=0x30 g=0x20 r=0x10
        ColorRGBA c = ImageRaster.create(abgr, Format.ABGR8_SRGB_Pack32, 1, 1, false).getPixel(0, 0);
        assertEquals(0x10 / 255f, c.r, EPSILON);
        assertEquals(0x20 / 255f, c.g, EPSILON);
        assertEquals(0x30 / 255f, c.b, EPSILON);
        assertEquals(0x40 / 255f, c.a, EPSILON);

        ByteBuffer rgb565 = BufferUtils.createByteBuffer(2).order(ByteOrder.nativeOrder());
        ImageRaster r565 = ImageRaster.create(rgb565, Format.RGB565_UNorm_Pack16, 1, 1, false);
        r565.setPixel(0, 0, ColorRGBA.Red);
        assertEquals((short) 0xF800, rgb565.getShort(0));
        assertEquals(1f, r565.getPixel(0, 0).a, EPSILON);

        ByteBuffer rgb5a1 = BufferUtils.createByteBuffer(2).order(ByteOrder.nativeOrder());
        ImageRaster r5a1 = ImageRaster.create(rgb5a1, Format.RGB5A1_UNorm_Pack16, 1, 1, false);
        r5a1.setPixel(0, 0, new ColorRGBA(0, 0, 1, 1));
        assertEquals((short) 0x003F, rgb5a1.getShort(0));
    }

    @Test
    public void testComponentOrderAndFloats() {
        ByteBuffer bgra = bytes(30, 20, 10, 40);
        ColorRGBA c = ImageRaster.create(bgra, Format.BGRA8_SRGB, 1, 1, false).getPixel(0, 0);
        assertEquals(10 / 255f, c.r, EPSILON);
        assertEquals(30 / 255f, c.b, EPSILON);

        ByteBuffer half = BufferUtils.createByteBuffer(8);
        ImageRaster h = ImageRaster.create(half, Format.RGBA16_SFloat, 1, 1, false);
        h.setPixel(0, 0, new ColorRGBA(2.5f, -1f, 0.25f, 1f));
        ColorRGBA read = h.getPixel(0, 0);
        assertEquals(2.5f, read.r, EPSILON);
        assertEquals(-1f, read.g, EPSILON);
        assertTrue(h.isFloatingPoint());

        ColorRGBA r = ImageRaster.create(bytes(128), Format.R8_UNorm, 1, 1, false).getPixel(0, 0);
        assertEquals(1f, r.g, EPSILON); // absent components read as 1
        assertFalse(ImageRaster.isSupported(Format.R32_SInt));
        assertFalse(ImageRaster.isSupported(Format.BC1_RGB_UNorm));
    }

    /*----------------------*\
    | IMAGES ON THE DEVICE   |
    \*----------------------*/

    @Test
    public void testDeviceGeneratesWhenSupported() {
        FakeEngine engine = new FakeEngine();
        FakeImage image = new FakeImage(Format.RGBA8_UNorm, 4, 4, 1, 3, true);

        assertEquals(MipMapGenerator.Method.Device,
                MipMapGenerator.generateMipMaps(engine.allocator, engine.pool, image.proxy, true, false));
        assertTrue(engine.log.contains("generate"));
        assertEquals(0, engine.buffers);
    }

    @Test
    public void testAlphaWeightedSrgbFallsBackToHost() {
        FakeEngine engine = new FakeEngine();
        FakeImage image = new FakeImage(Format.RGBA8_SRGB, 2, 2, 1, 2, true);
        image.fill(0, 0, 255, 255, 255, 255);

        // the default filtering of sRGB images with alpha weights by alpha, which devices cannot do
        assertEquals(MipMapGenerator.Method.Host,
                MipMapGenerator.generateMipMaps(engine.allocator, engine.pool, image.proxy));
        assertFalse(engine.log.contains("generate"));
        assertArrayEquals(new byte[] {(byte) 255, (byte) 255, (byte) 255, (byte) 255}, image.levels[1]);
    }

    @Test
    public void testHostFallbackFillsEveryLevelAndLayer() {
        FakeEngine engine = new FakeEngine();
        FakeImage image = new FakeImage(Format.RGBA8_UNorm, 4, 2, 2, 3, false);
        image.fill(0, 0, 200, 0, 0, 255);
        image.fill(0, 1, 0, 100, 0, 255);

        assertEquals(MipMapGenerator.Method.Host,
                MipMapGenerator.generateMipMaps(engine.allocator, engine.pool, image.proxy, true, false));

        // level 1 is 2x1 and level 2 is 1x1, for each of the two layers
        assertEquals(2 * 1 * 4 * 2, image.levels[1].length);
        assertEquals(200, image.levels[1][0] & 0xFF);
        assertEquals(100, image.levels[1][2 * 4 + 1] & 0xFF);
        assertEquals(200, image.levels[2][0] & 0xFF);
        assertEquals(100, image.levels[2][4 + 1] & 0xFF);
        // the image is left in the layout it was in
        assertEquals(EngineImage.Layout.ShaderReadOnlyOptimal, image.layout);
        assertEquals(2, engine.buffers);
        assertEquals(2, engine.destroyed);
    }

    @Test
    public void testUnsupportedImagesAreRejected() {
        FakeEngine engine = new FakeEngine();
        FakeImage integer = new FakeImage(Format.R32_SInt, 2, 2, 1, 2, false);
        assertThrows(UnsupportedOperationException.class,
                () -> MipMapGenerator.generateMipMaps(engine.allocator, engine.pool, integer.proxy));

        FakeImage undefined = new FakeImage(Format.RGBA8_UNorm, 2, 2, 1, 2, false);
        undefined.layout = EngineImage.Layout.Undefined;
        assertThrows(IllegalStateException.class,
                () -> MipMapGenerator.generateMipMaps(engine.allocator, engine.pool, undefined.proxy, true, false));

        FakeImage single = new FakeImage(Format.RGBA8_UNorm, 2, 2, 1, 1, false);
        assertEquals(MipMapGenerator.Method.None,
                MipMapGenerator.generateMipMaps(engine.allocator, engine.pool, single.proxy));
    }

    private static ByteBuffer bytes(int... values) {
        ByteBuffer b = BufferUtils.createByteBuffer(values.length);
        for (int v : values) {
            b.put((byte) v);
        }
        b.flip();
        return b;
    }

    /**
     * An image whose mip levels are byte arrays, each holding every layer tightly packed.
     */
    private static final class FakeImage {

        final Format format;
        final int width, height, layers;
        final byte[][] levels;
        final boolean deviceGeneration;
        EngineImage.Layout layout = EngineImage.Layout.ShaderReadOnlyOptimal;
        final EngineImage proxy;

        FakeImage(Format format, int width, int height, int layers, int levelCount, boolean deviceGeneration) {
            this.format = format;
            this.width = width;
            this.height = height;
            this.layers = layers;
            this.deviceGeneration = deviceGeneration;
            levels = new byte[levelCount][];
            for (int l = 0; l < levelCount; l++) {
                levels[l] = new byte[Math.max(1, width >> l) * Math.max(1, height >> l) * layers * format.getBytes()];
            }
            proxy = (EngineImage) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EngineImage.class},
                    (p, m, a) -> {
                        switch (m.getName()) {
                            case "getFormat": return format;
                            case "getType": return EngineImage.Type.TwoDimensional;
                            case "getSize": return new IntVector(width, height, 1);
                            case "getMipLevels": return levels.length;
                            case "getArrayLayers": return layers;
                            case "getSamples": return 1;
                            case "getLayout": return layout;
                            case "getRoles": return Flag.of(EngineImage.Role.TransferSrc, EngineImage.Role.TransferDst,
                                    EngineImage.Role.Sampled);
                            case "isMipmapGenerationSupported": return deviceGeneration;
                            case "transitionLayout": layout = (EngineImage.Layout) a[1]; return null;
                            case "generateMipmaps": ((CommandBuffer) a[0]).cmdGenerateMipmaps((EngineImage) p); return null;
                            case "getLifecycle": return null;
                            case "toString": return "FakeImage(" + format + ")";
                            case "hashCode": return System.identityHashCode(p);
                            case "equals": return p == a[0];
                            default: throw new UnsupportedOperationException(m.getName());
                        }
                    });
            IMAGES.put(proxy, this);
        }

        void fill(int level, int layer, int... texel) {
            int texels = Math.max(1, width >> level) * Math.max(1, height >> level);
            int start = layer * texels * texel.length;
            for (int t = 0; t < texels; t++) {
                for (int c = 0; c < texel.length; c++) {
                    levels[level][start + t * texel.length + c] = (byte) texel[c];
                }
            }
        }

        static FakeImage of(EngineImage image) {
            return IMAGES.get(image);
        }

    }

    private static final java.util.Map<EngineImage, FakeImage> IMAGES = new java.util.IdentityHashMap<>();

    /**
     * An engine whose commands run when recorded, copying between fake images and host buffers.
     */
    private static final class FakeEngine {

        final List<String> log = new ArrayList<>();
        int buffers, destroyed;
        final MemoryAllocator allocator = (MemoryAllocator) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {MemoryAllocator.class}, (p, m, a) -> {
                    if (m.getName().equals("createBuffer")) {
                        buffers++;
                        return buffer((Integer) a[1]);
                    }
                    throw new UnsupportedOperationException(m.getName());
                });
        final CommandPool pool = (CommandPool) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {CommandPool.class}, (p, m, a) -> {
                    if (m.getName().equals("allocate")) {
                        return commands();
                    }
                    throw new UnsupportedOperationException(m.getName());
                });

        GpuBuffer buffer(int capacity) {
            DataBuffer data = new DataBuffer(BufferUtils.createByteBuffer(capacity));
            return (GpuBuffer) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {GpuBuffer.class},
                    (p, m, a) -> {
                        switch (m.getName()) {
                            case "cache": return data;
                            case "capacity": return capacity;
                            case "offset": return 0;
                            case "flushCache": case "invalidateCache": log.add(m.getName()); return null;
                            case "destroy": destroyed++; return null;
                            case "getLifecycle": return null;
                            case "hashCode": return System.identityHashCode(p);
                            case "equals": return p == a[0];
                            case "toString": return "FakeBuffer";
                            default: throw new UnsupportedOperationException(m.getName());
                        }
                    });
        }

        CommandBuffer commands() {
            return (CommandBuffer) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {CommandBuffer.class},
                    (p, m, a) -> {
                        switch (m.getName()) {
                            case "beginRecording": case "endRecording": case "submit": case "awaitCompletion":
                            case "useResource": case "cmdTransitionLayout":
                                return null;
                            case "cmdGenerateMipmaps": log.add("generate"); return null;
                            case "cmdCopy":
                                if (a[0] instanceof EngineImage) {
                                    copy((EngineImage) a[0], (GpuBuffer) a[1], (BufferImageCopy) a[2], true);
                                } else {
                                    copy((EngineImage) a[1], (GpuBuffer) a[0], (BufferImageCopy) a[2], false);
                                }
                                return null;
                            case "hashCode": return System.identityHashCode(p);
                            case "equals": return p == a[0];
                            case "toString": return "FakeCommands";
                            default: throw new UnsupportedOperationException(m.getName());
                        }
                    });
        }

        private void copy(EngineImage image, GpuBuffer buffer, BufferImageCopy copy, boolean download) {
            FakeImage img = FakeImage.of(image);
            ByteBuffer mem = buffer.cache().getBytes();
            for (BufferImageCopy.Region r : copy.getRegions()) {
                IntVector s = r.getImageSize();
                int layerBytes = s.x * s.y * s.z * img.format.getBytes();
                int start = r.getImageBaseLayer() * layerBytes;
                int length = r.getImageLayerCount() * layerBytes;
                byte[] level = img.levels[r.getImageMipLevel()];
                for (int i = 0; i < length; i++) {
                    if (download) {
                        mem.put(r.getBufferOffset() + i, level[start + i]);
                    } else {
                        level[start + i] = mem.get(r.getBufferOffset() + i);
                    }
                }
            }
        }

    }

}
