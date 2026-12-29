package com.jme3.vulkan.image;

import com.jme3.asset.AssetKey;
import com.jme3.asset.stb.StbImageLoader;
import com.jme3.commands.Commands;
import com.jme3.memory.MemoryAllocator;
import com.jme3.formats.Format;
import com.jme3.image.ImageKey;
import com.jme3.image.ImageUploader;
import com.jme3.image.ImageData;
import com.jme3.image.GpuImage;

import java.nio.ByteBuffer;

/**
 * Loads images with stb_image and uploads them to new sampled {@link GpuImage}s on the device,
 * in {@link GpuImage.Layout#ShaderReadOnlyOptimal}, owned by the caller. Assets must be loaded
 * with an {@link ImageKey}.
 * <p>
 * Three channel images are widened to four channels with opaque alpha, as few devices can sample
 * three channel formats.
 * <p>
 * Images are uploaded with an {@link ImageUploader}, through the loading thread's
 * {@link Commands command session}, or a temporary command buffer if
 * none is open.
 */
public class VulkanStbImageLoader extends StbImageLoader<GpuImage> {

    private final ImageUploader uploader;

    /**
     * Creates a loader.
     *
     * @param allocator allocates the images and the staging memory to upload them through
     */
    public VulkanStbImageLoader(MemoryAllocator allocator) {
        this.uploader = new ImageUploader(allocator);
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
    protected GpuImage createImage(ByteBuffer data, int width, int height, Format format) {
        return uploader.upload(new ImageData(data, width, height, format));
    }

}
