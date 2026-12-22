package com.jme3.vulkan.images;

import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.images.newimage.EngineImage;

import java.util.Objects;

/**
 * Uploads decoded {@link VulkanImageLoader.ImageData image data} to new sampled images on the
 * device, for image loaders.
 * <p>
 * An uploader is used by one thread at a time, like the loader owning it; the command pool may
 * be shared by every uploader and by other threads, as the uploader holds the pool's monitor
 * while recording into it and submitting. The pool should be created with
 * {@link CommandPool.Create#ResetCommandBuffer}, so each uploader reuses one command buffer;
 * otherwise every image allocates a new command buffer, which stays allocated until the pool is
 * destroyed or reset.
 * <p>
 * Uploads wait for the transfer to complete, so the image can be used by any queue once
 * uploaded.
 */
public class ImageUploader {

    private final MemoryAllocator allocator;
    private final CommandPool pool;
    // reused for every transfer if the pool allows resetting command buffers
    private CommandBuffer commands;

    /**
     * @param allocator allocates the images and the staging memory to upload them through
     * @param pool pool to allocate the transfer commands from, not owned; its queue must
     *             support transfers and the image layout transitions to shader reads,
     *             e.g. a graphics queue
     */
    public ImageUploader(MemoryAllocator allocator, CommandPool pool) {
        this.allocator = Objects.requireNonNull(allocator);
        this.pool = Objects.requireNonNull(pool);
    }

    /**
     * Uploads {@code data} to a new image, and waits for the transfer to complete.
     *
     * @param data texels to upload, read from the buffer's position
     * @return new image, owned by the caller, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     * @see VulkanImageLoader#recordUpload(MemoryAllocator, CommandBuffer, VulkanImageLoader.ImageData)
     */
    public EngineImage upload(VulkanImageLoader.ImageData data) {
        CommandBuffer cmd;
        EngineImage image;
        // the pool, and command buffers allocated from it, must not be used by two threads at once
        synchronized (pool) {
            cmd = acquireCommands();
            cmd.beginRecording();
            try {
                image = VulkanImageLoader.recordUpload(allocator, cmd, data);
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

}
