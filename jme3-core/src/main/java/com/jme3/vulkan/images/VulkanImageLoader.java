package com.jme3.vulkan.images;

import com.jme3.asset.*;
import com.jme3.math.IntVector;
import com.jme3.util.BufferUtils;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferUShort;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

public class VulkanImageLoader implements AssetLoader {

    @Override
    public Object load(AssetInfo info) throws IOException {
        if (ImageIO.getImageReadersBySuffix(info.getKey().getExtension()) != null) {
            boolean flip = ((Key)info.getKey()).isFlip();
            try (InputStream stream = info.openStream(); BufferedInputStream bin = new BufferedInputStream(stream)) {
                ImageData data = load(bin, flip);
                if (data == null) {
                    throw new AssetLoadException("The given image cannot be loaded " + info.getKey());
                }
                if (info.getKey() instanceof ImageKey) {
                    ImageKey key = (ImageKey)info.getKey();
                    return upload(key.getAllocator(), key.getPool(), data);
                }
                return data;
            }
        }
        throw new AssetLoadException("Image extension " + info.getKey().getExtension() + " is not supported.");
    }

    public ImageData load(InputStream in, boolean flip) throws IOException {
        ImageIO.setUseCache(false);
        BufferedImage img = ImageIO.read(in);
        if (img == null){
            return null;
        }
        return load(img, flip);
    }

    public ImageData load(BufferedImage img, boolean flipY) {
        int width = img.getWidth();
        int height = img.getHeight();
        byte[] data = (byte[])extractImageData(img);
        switch (img.getType()) {
            case BufferedImage.TYPE_4BYTE_ABGR: { // most common in PNG images w/ alpha
                if (flipY) {
                    flipImage(data, width, height, 32);
                }
                ByteBuffer buffer = BufferUtils.createByteBuffer(width * height * 4);
                buffer.put(data).flip();
                return new ImageData(buffer, width, height, Format.ABGR8_SRGB_Pack32);
            }
            case BufferedImage.TYPE_3BYTE_BGR: { // most common in JPEG images
                if (flipY) {
                    flipImage(data, width, height, 24);
                }
                ByteBuffer buffer = BufferUtils.createByteBuffer(width * height * 3);
                buffer.put(data).flip();
                return new ImageData(buffer, width, height, Format.BGR8_SRGB);
            }
            case BufferedImage.TYPE_BYTE_GRAY: { // grayscale fonts
                if (flipY) {
                    flipImage(data, width, height, 8);
                }
                ByteBuffer buffer = BufferUtils.createByteBuffer(width * height);
                buffer.put(data).flip();
                return new ImageData(buffer, width, height, Format.R8_SRGB);
            }
        }
        if (img.getTransparency() == Transparency.OPAQUE) {
            ByteBuffer buffer = BufferUtils.createByteBuffer(img.getWidth() * img.getHeight() * 4);
            for (int y = 0; y < height; y++) {
                int ny = y;
                if (flipY) {
                    ny = height - y - 1;
                }
                for (int x = 0; x < width; x++) {
                    int rgb = img.getRGB(x, ny);
                    byte r = (byte) ((rgb & 0x00FF0000) >> 16);
                    byte g = (byte) ((rgb & 0x0000FF00) >> 8);
                    byte b = (byte) ((rgb & 0x000000FF));
                    byte a = Byte.MAX_VALUE;
                    buffer.put(r).put(g).put(b).put(a);
                }
            }
            buffer.flip();
            return new ImageData(buffer, width, height, Format.RGBA8_SRGB);
        } else {
            ByteBuffer buffer = BufferUtils.createByteBuffer(img.getWidth() * img.getHeight() * 4);
            for (int y = 0; y < height; y++) {
                int ny = y;
                if (flipY) {
                    ny = height - y - 1;
                }
                for (int x = 0; x < width; x++) {
                    int rgb = img.getRGB(x,ny);
                    byte a = (byte) ((rgb & 0xFF000000) >> 24);
                    byte r = (byte) ((rgb & 0x00FF0000) >> 16);
                    byte g = (byte) ((rgb & 0x0000FF00) >> 8);
                    byte b = (byte) ((rgb & 0x000000FF));
                    buffer.put(r).put(g).put(b).put(a);
                }
            }
            buffer.flip();
            return new ImageData(buffer, width, height, Format.RGBA8_SRGB);
        }
    }

    private Object extractImageData(BufferedImage img) {
        DataBuffer buf = img.getRaster().getDataBuffer();
        switch (buf.getDataType()) {
            case DataBuffer.TYPE_BYTE: {
                DataBufferByte byteBuf = (DataBufferByte) buf;
                return byteBuf.getData();
            }
            case DataBuffer.TYPE_USHORT: {
                DataBufferUShort shortBuf = (DataBufferUShort) buf;
                return shortBuf.getData();
            }
            default: throw new UnsupportedOperationException("Image data type not supported: " + buf.getDataType());
        }
    }

    private void flipImage(byte[] img, int width, int height, int bpp) {
        int scSz = (width * bpp) / 8;
        byte[] sln = new byte[scSz];
        for (int y1 = 0; y1 < height / 2; y1++) {
            int y2 = height - y1 - 1;
            System.arraycopy(img, y1 * scSz, sln, 0,         scSz);
            System.arraycopy(img, y2 * scSz, img, y1 * scSz, scSz);
            System.arraycopy(sln, 0,         img, y2 * scSz, scSz);
        }
    }

    /**
     * Uploads {@code data} to a new sampled image through a staging buffer, waiting until the
     * upload completes.
     *
     * @param allocator allocator to create the image and staging buffer from
     * @param transferPool pool to allocate the upload commands from
     * @param data image data to upload
     * @return image in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     */
    public static EngineImage upload(MemoryAllocator allocator, CommandPool transferPool, ImageData data) {
        int size = data.getBuffer().capacity();
        GpuBuffer staging = allocator.createBuffer(BufferType.Streaming, size, GpuBuffer.Role.TransferSrc);
        try {
            MemoryUtil.memCopy(MemoryUtil.memAddress(data.getBuffer(), 0), staging.cache().getAddress(), size);
            staging.flushCache();
            EngineImage image = allocator.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                    .setSize(data.getWidth(), data.getHeight(), 1)
                    .setFormat(data.getFormat())
                    .setTiling(EngineImage.Tiling.Optimal)
                    .setRoles(Flag.of(EngineImage.Role.TransferDst, EngineImage.Role.Sampled)));
            CommandBuffer commands = transferPool.allocate(CommandBuffer.Level.Primary);
            commands.beginRecording();
            image.transitionLayout(commands, EngineImage.Layout.TransferDstOptimal);
            commands.cmdCopy(staging, image, new BufferImageCopy().add(0,
                    new IntVector(data.getWidth(), data.getHeight(), 1), EngineImage.Aspect.Color));
            image.transitionLayout(commands, EngineImage.Layout.ShaderReadOnlyOptimal);
            commands.endRecording();
            commands.submit();
            commands.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
            return image;
        } finally {
            staging.destroy();
        }
    }

    public static Key<ImageData> key(String name) {
        return new Key<>(name);
    }

    public static ImageKey key(MemoryAllocator allocator, CommandPool pool, String name) {
        return new ImageKey(allocator, pool, name);
    }

    public static class Key <T> extends AssetKey<T> {

        private boolean flip;

        public Key(String name) {
            this(name, false);
        }

        public Key(String name, boolean flip) {
            super(name);
            this.flip = flip;
        }

        public void setFlip(boolean flip) {
            this.flip = flip;
        }

        public boolean isFlip() {
            return flip;
        }

    }

    /**
     * Key that loads an image straight to an {@link EngineImage} on the device.
     */
    public static class ImageKey extends Key<EngineImage> {

        private final MemoryAllocator allocator;
        private final CommandPool pool;

        public ImageKey(MemoryAllocator allocator, CommandPool pool, String name) {
            this(allocator, pool, name, false);
        }

        public ImageKey(MemoryAllocator allocator, CommandPool pool, String name, boolean flip) {
            super(name, flip);
            this.allocator = allocator;
            this.pool = pool;
        }

        public MemoryAllocator getAllocator() {
            return allocator;
        }

        public CommandPool getPool() {
            return pool;
        }

    }

    public static class ImageData {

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

}
