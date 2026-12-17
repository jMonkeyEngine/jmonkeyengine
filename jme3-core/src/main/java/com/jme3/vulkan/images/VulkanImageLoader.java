package com.jme3.vulkan.images;

import com.jme3.asset.*;
import com.jme3.math.IntVector;
import com.jme3.util.BufferUtils;
import com.jme3.vulkan.buffer.GpuBuffer;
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
import java.util.Objects;

/**
 * Loads images that {@link ImageIO} can decode. What is loaded depends on the key:
 * <ul>
 * <li>{@link Key Key&lt;ImageData&gt;} loads the decoded texels into host memory, as
 * {@link ImageData}, e.g. to read them with an {@link com.jme3.texture.image.ImageRaster};</li>
 * <li>{@link ImageKey} loads them all the way to a new sampled {@link EngineImage} on the device,
 * in {@link EngineImage.Layout#ShaderReadOnlyOptimal}, owned by the caller. This takes a loader
 * {@link #VulkanImageLoader(MemoryAllocator, CommandPool) created with a command pool}, which it
 * records and submits the transfer from.</li>
 * </ul>
 * <p>
 * The asset manager creates a loader per loading thread, so a loader is used by one thread at a
 * time; the command pool may be shared by every loader and by other threads, as the loader holds
 * the pool's monitor while recording into it and submitting. The pool should be created with
 * {@link CommandPool.Create#ResetCommandBuffer}, so each loader reuses one command buffer;
 * otherwise every image allocates a new command buffer, which stays allocated until the pool is
 * destroyed or reset.
 * <p>
 * Loads wait for the transfer to complete, so the image can be used by any queue once loaded.
 */
public class VulkanImageLoader implements AssetLoader {

    private final MemoryAllocator allocator;
    private final CommandPool pool;
    // reused for every transfer if the pool allows resetting command buffers
    private CommandBuffer commands;

    /**
     * Creates a loader that loads images into host memory only, i.e. with {@link Key}.
     */
    public VulkanImageLoader() {
        this.allocator = null;
        this.pool = null;
    }

    /**
     * Creates a loader that also transfers images to the device, for {@link ImageKey}.
     *
     * @param allocator allocates the images and the staging memory to upload them through
     * @param pool pool to allocate the transfer commands from, not owned; its queue must
     *             support transfers and the image layout transitions to shader reads,
     *             e.g. a graphics queue
     */
    public VulkanImageLoader(MemoryAllocator allocator, CommandPool pool) {
        this.allocator = Objects.requireNonNull(allocator);
        this.pool = Objects.requireNonNull(pool);
    }

    @Override
    public Object load(AssetInfo info) throws IOException {
        AssetKey<?> key = info.getKey();
        if (!ImageIO.getImageReadersBySuffix(key.getExtension()).hasNext()) {
            throw new AssetLoadException("Image extension " + key.getExtension() + " is not supported.");
        }
        if (key instanceof ImageKey && pool == null) {
            throw new AssetLoadException("Cannot load " + key + " to the device: the loader registered for \""
                    + key.getExtension() + "\" was not given a command pool.");
        }
        boolean flip = key instanceof Key && ((Key<?>)key).isFlip();
        ImageData data;
        try (InputStream stream = info.openStream(); BufferedInputStream bin = new BufferedInputStream(stream)) {
            data = load(bin, flip);
        }
        if (data == null) {
            throw new AssetLoadException("The given image cannot be loaded " + key);
        }
        return key instanceof ImageKey ? transfer(data) : data;
    }

    /**
     * Uploads {@code data} to a new image with the loader's command pool, and waits for the
     * transfer to complete.
     */
    private EngineImage transfer(ImageData data) {
        CommandBuffer cmd;
        EngineImage image;
        // the pool, and command buffers allocated from it, must not be used by two threads at once
        synchronized (pool) {
            cmd = acquireCommands();
            cmd.beginRecording();
            try {
                image = recordUpload(allocator, cmd, data);
            } finally {
                cmd.endRecording();
            }
            cmd.submit();
        }
        cmd.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
        return image;
    }

    private CommandBuffer acquireCommands() {
        if (commands != null && pool.getFlags().contains(CommandPool.Create.ResetCommandBuffer)) {
            commands.reset();
        } else {
            commands = pool.allocate(CommandBuffer.Level.Primary);
        }
        return commands;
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
     * Records into {@code cmd} the upload of {@code data} to a new sampled 2D image, through
     * {@link MemoryAllocator#allocateStaging staging memory} owned by {@code cmd}. The image is
     * usable once {@code cmd} has been submitted and completed.
     *
     * @param allocator allocates the image and the staging memory
     * @param cmd command buffer being recorded, whose queue supports transfers and the
     *            transition to shader reads
     * @param data texels to upload, read from the buffer's position
     * @return new image, owned by the caller, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     *         once {@code cmd} completes
     * @throws IllegalArgumentException if {@code data}'s buffer holds too few texels
     */
    public static EngineImage recordUpload(MemoryAllocator allocator, CommandBuffer cmd, ImageData data) {
        int size = data.getWidth() * data.getHeight() * data.getFormat().getBytes();
        if (data.getBuffer().remaining() < size) {
            throw new IllegalArgumentException("Got " + data.getBuffer().remaining() + " bytes of data for an image of "
                    + size + " bytes.");
        }
        GpuBuffer staging = allocator.allocateStaging(cmd, size);
        MemoryUtil.memCopy(MemoryUtil.memAddress(data.getBuffer()), staging.cache().getAddress(), size);
        staging.flushCache();
        EngineImage image = allocator.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setSize(data.getWidth(), data.getHeight(), 1)
                .setFormat(data.getFormat())
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(Flag.of(EngineImage.Role.TransferDst, EngineImage.Role.Sampled)));
        try {
            image.transitionLayout(cmd, EngineImage.Layout.TransferDstOptimal);
            cmd.cmdCopy(staging, image, new BufferImageCopy().add(0,
                    new IntVector(data.getWidth(), data.getHeight(), 1), EngineImage.Aspect.Color));
            image.transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
        } catch (RuntimeException e) {
            image.destroy();
            throw e;
        }
        return image;
    }

    /**
     * Uploads {@code data} to a new sampled image with a new command buffer from
     * {@code transferPool}, waiting until the upload completes.
     *
     * @param allocator allocator to create the image and staging memory from
     * @param transferPool pool to allocate the upload commands from
     * @param data image data to upload
     * @return image in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     * @see #recordUpload(MemoryAllocator, CommandBuffer, ImageData)
     */
    public static EngineImage upload(MemoryAllocator allocator, CommandPool transferPool, ImageData data) {
        CommandBuffer cmd = transferPool.allocate(CommandBuffer.Level.Primary);
        cmd.beginRecording();
        EngineImage image;
        try {
            image = recordUpload(allocator, cmd, data);
        } finally {
            cmd.endRecording();
        }
        cmd.submit();
        cmd.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
        return image;
    }

    /**
     * @param name path of the image
     * @return key loading the image into host memory
     */
    public static Key<ImageData> key(String name) {
        return new Key<>(name);
    }

    /**
     * @param name path of the image
     * @return key loading the image to the device
     */
    public static ImageKey imageKey(String name) {
        return new ImageKey(name);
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

        // flipped and unflipped loads of the same image are different assets
        @Override
        public boolean equals(Object o) {
            return super.equals(o) && flip == ((Key<?>)o).flip;
        }

        @Override
        public int hashCode() {
            return 31 * super.hashCode() + Boolean.hashCode(flip);
        }

    }

    /**
     * Key that loads an image all the way to an {@link EngineImage} on the device, which takes
     * the loader registered for its extension to have a command pool. Each load returns the
     * same image while cached, so it must not be destroyed while the asset manager may still
     * give it out.
     */
    public static class ImageKey extends Key<EngineImage> {

        public ImageKey(String name) {
            this(name, false);
        }

        public ImageKey(String name, boolean flip) {
            super(name, flip);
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
