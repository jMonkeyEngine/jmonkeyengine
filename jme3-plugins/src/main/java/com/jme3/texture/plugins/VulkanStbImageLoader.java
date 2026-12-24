package com.jme3.texture.plugins;

import java.nio.ByteBuffer;

import com.jme3.asset.AssetKey;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ImageKey;
import com.jme3.vulkan.images.ImageUploader;
import com.jme3.vulkan.images.VulkanImageLoader;
import com.jme3.vulkan.images.newimage.EngineImage;

/**
 * Loads images with stb_image and uploads them to new sampled {@link EngineImage}s on the device,
 * in {@link EngineImage.Layout#ShaderReadOnlyOptimal}, owned by the caller. Assets must be loaded
 * with an {@link ImageKey}.
 * <p>
 * Three channel images are widened to four channels with opaque alpha, as few devices can sample
 * three channel formats.
 * <p>
 * The asset manager creates a loader per loading thread, so a loader is used by one thread at a
 * time; the command pool may be shared by every loader and by other threads. Images are uploaded
 * with an {@link ImageUploader}, which describes how the pool is used.
 */
public class VulkanStbImageLoader extends StbImageLoader<EngineImage> {

    private final ImageUploader uploader;

    /**
     * @param allocator allocates the images and the staging memory to upload them through
     * @param pool pool to allocate the transfer commands from, not owned; its queue must
     *             support transfers and the image layout transitions to shader reads,
     *             e.g. a graphics queue
     */
    public VulkanStbImageLoader(MemoryAllocator allocator, CommandPool pool) {
        this.uploader = new ImageUploader(allocator, pool);
    }

    @Override
    protected int outputChannels(int channels) {
        return channels == 3 ? 4 : channels;
    }

    @Override
    protected boolean isFlipY(AssetKey<?> key) {
        if (!(key instanceof ImageKey)) {
            throw new ClassCastException("Key must be " + ImageKey.class.getName());
        }
        return ((ImageKey) key).isFlip();
    }

    @Override
    protected boolean isSrgb(AssetKey<?> key) {
        return ((ImageKey) key).isSrgb();
    }

    @Override
    protected EngineImage createImage(ByteBuffer data, int width, int height, Format format) {
        return uploader.upload(new VulkanImageLoader.ImageData(data, width, height, format));
    }

}
