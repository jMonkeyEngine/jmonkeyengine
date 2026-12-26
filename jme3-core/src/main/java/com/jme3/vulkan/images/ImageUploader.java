package com.jme3.vulkan.images;

import com.jme3.math.IntVector;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.util.Objects;

/**
 * Uploads decoded {@link ImageData image data} to new sampled images on the device, for image
 * loaders.
 * <p>
 * Uploads are recorded into the current thread's {@link Commands command session}. With no
 * session open, they go to a temporary command buffer from the thread's own pool, which is
 * submitted and waited on, so the image can be used by any queue once uploaded. Commands must
 * then have a {@link Commands#setTemporaryPools temporary pool factory}, whose queue supports
 * transfers and the transition to shader reads, e.g. a graphics queue. Inside a session the
 * image is usable once the session's command buffer completes.
 */
public class ImageUploader {

    private final MemoryAllocator allocator;

    /**
     * @param allocator allocates the images and the staging memory to upload them through
     */
    public ImageUploader(MemoryAllocator allocator) {
        this.allocator = Objects.requireNonNull(allocator);
    }

    /**
     * Uploads {@code data} to a new image with {@link #upload(MemoryAllocator, ImageData)}.
     *
     * @param data texels to upload, read from the buffer's position
     * @return new image, owned by the caller, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     */
    public EngineImage upload(ImageData data) {
        return upload(allocator, data);
    }

    /**
     * Uploads {@code data} to a new image, recorded into the current thread's command session;
     * with no session open, the upload is submitted and has completed when this returns.
     *
     * @param allocator allocates the image and the staging memory
     * @param data texels to upload, read from the buffer's position
     * @return new image, owned by the caller, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     *         once the session's command buffer completes
     * @throws IllegalStateException if no session is open and Commands has no temporary pool
     *                               factory
     * @see #recordUpload(MemoryAllocator, CommandBuffer, ImageData)
     */
    public static EngineImage upload(MemoryAllocator allocator, ImageData data) {
        try (Commands.Session s = Commands.acquire()) {
            return recordUpload(allocator, s.get(), data);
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
        staging.flushCache(cmd);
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

}
