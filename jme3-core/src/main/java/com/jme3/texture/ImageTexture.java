package com.jme3.texture;

import com.jme3.math.IntVector;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.BufferImageCopy;
import com.jme3.vulkan.images.VulkanImageLoader.ImageData;
import com.jme3.vulkan.images.newimage.BasicTexture;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * {@link Texture} that owns its image: destroying the texture destroys the image and the view.
 * The sampler is not owned, since samplers are meant to be shared between textures.
 * <p>
 * One class covers every kind of texture: the image's {@link ImageInfo} decides whether it is 1D,
 * 2D or 3D, and how many array layers it has, and the view sees all of it as the matching
 * {@link ImageView.Type#of(EngineImage) view type}, e.g. a 2D image with several layers is
 * viewed as a 2D array, and a {@link ImageInfo#setCubeCompatible() cube compatible} one with 6
 * layers as a cube map. This replaces OpenGL's {@code Texture2D}, {@code Texture3D} and
 * {@code TextureArray}, whose wrap and filter settings are now the sampler's.
 * <p>
 * To pair a sampler with a view the texture should not own, such as a view of a frame
 * buffer's attachment, use {@link BasicTexture}.
 */
public class ImageTexture implements Texture, Destructable {

    private final EngineImage image;
    private final ImageView view;
    private final Sampler sampler;

    /**
     * Creates a texture that views all of {@code image} with the
     * {@link ImageView.Type#of(EngineImage) detected} view type, and takes ownership of it.
     *
     * @param image image to view and own
     * @param sampler sampler to read the image with, not owned
     */
    public ImageTexture(EngineImage image, Sampler sampler) {
        this(image, ImageView.Type.of(image), sampler);
    }

    /**
     * Creates a texture that views all of {@code image} as {@code viewType}, and takes
     * ownership of it, e.g. to view a single layer image as a one layer array.
     *
     * @param image image to view and own
     * @param viewType type of the view, which must be compatible with the image
     * @param sampler sampler to read the image with, not owned
     */
    public ImageTexture(EngineImage image, ImageView.Type viewType, Sampler sampler) {
        this.image = Objects.requireNonNull(image);
        this.sampler = Objects.requireNonNull(sampler);
        // destroyed along with the image
        this.view = new ImageView(image, viewType);
    }

    /**
     * Creates a texture with a new, uninitialized image described by {@code info}. The image
     * starts in {@link ImageInfo#getLayout() info's layout}, so it must be written, e.g. by
     * rendering to it, and transitioned to a readable layout before it is sampled.
     *
     * @param allocator allocates the image
     * @param info description of the image; {@link EngineImage.Role#Sampled} is added to its roles
     * @param sampler sampler to read the image with, not owned
     * @return new texture
     */
    public static ImageTexture create(MemoryAllocator allocator, ImageInfo info, Sampler sampler) {
        ImageInfo sampled = new ImageInfo(info).addRoles(EngineImage.Role.Sampled);
        return new ImageTexture(allocator.createImage(sampled), sampler);
    }

    /**
     * Creates a 2D texture to render to and then sample, e.g. a shadow map or a post processing
     * target. Depth formats are given the depth/stencil attachment role, others the color
     * attachment role.
     *
     * @param allocator allocates the image
     * @param format format of the image
     * @param width width in pixels
     * @param height height in pixels
     * @param sampler sampler to read the image with, not owned
     * @return new texture
     */
    public static ImageTexture createTarget(MemoryAllocator allocator, Format format, int width, int height, Sampler sampler) {
        EngineImage.Role attachment = format.getAspects().isDepth()
                ? EngineImage.Role.DepthStencilAttachment : EngineImage.Role.ColorAttachment;
        return create(allocator, new ImageInfo(EngineImage.Type.TwoDimensional)
                .setFormat(format)
                .setSize(width, height, 1)
                .setRoles(Flag.of(attachment)), sampler);
    }

    /**
     * Creates a texture with a new image described by {@code info}, filled from {@code data},
     * and waits for the upload to finish. The data is tightly packed texels of mip level 0,
     * layer after layer, each layer row after row and, for 3D images, slice after slice.
     * <p>
     * Only mip level 0 is filled. Images with more mip levels have the rest undefined.
     *
     * @param allocator allocates the image and the staging buffer
     * @param transferPool pool to allocate the upload commands from
     * @param info description of the image; {@link EngineImage.Role#TransferDst} and
     *             {@link EngineImage.Role#Sampled} are added to its roles
     * @param data texels to upload, read from its position to its limit; not modified
     * @param sampler sampler to read the image with, not owned
     * @return new texture, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     * @throws IllegalArgumentException if {@code data} holds fewer bytes than the image's mip level 0
     */
    public static ImageTexture upload(MemoryAllocator allocator, CommandBuffer cmd, ImageInfo info,
                                      ByteBuffer data, Sampler sampler) {
        IntVector size = info.getSize();
        long bytes = (long)size.x * size.y * size.z * info.getArrayLayers() * info.getFormat().getBytes();
        if (data.remaining() < bytes) {
            throw new IllegalArgumentException("Got " + data.remaining() + " bytes of data for an image of "
                    + bytes + " bytes.");
        }
        GpuBuffer staging = allocator.createBuffer(BufferType.Streaming, (int)bytes, GpuBuffer.Role.TransferSrc);
        try {
            MemoryUtil.memCopy(MemoryUtil.memAddress(data), staging.cache().getAddress(), bytes);
            staging.flushCache();
            EngineImage image = allocator.createImage(new ImageInfo(info)
                    .addRoles(Flag.of(EngineImage.Role.TransferDst, EngineImage.Role.Sampled)));
            try {
                //CommandBuffer commands = transferPool.allocate(CommandBuffer.Level.Primary);
                //commands.beginRecording();
                image.transitionLayout(cmd, EngineImage.Layout.TransferDstOptimal);
                cmd.cmdCopy(staging, image, new BufferImageCopy().add(0, IntVector.ZERO, new IntVector(size),
                        0, 0, info.getArrayLayers(), info.getFormat().getAspects().getImageAspect()));
                // user should transition the image afterward themselves
                //image.transitionLayout(commands, EngineImage.Layout.ShaderReadOnlyOptimal);
                //commands.endRecording();
                //commands.submit();
                //commands.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
            } catch (RuntimeException e) {
                image.destroy();
                throw e;
            }
            return new ImageTexture(image, sampler);
        } finally {
            staging.destroy();
        }
    }

    /**
     * Creates a 2D texture from {@code layers}, or a 2D array texture if there is more than one
     * layer, and waits for the upload to finish.
     *
     * @param allocator allocates the image and the staging buffer
     * @param transferPool pool to allocate the upload commands from
     * @param sampler sampler to read the image with, not owned
     * @param layers texels of each layer, all of the same size and format
     * @return new texture, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     * @throws IllegalArgumentException if no layers are given, they differ in size or format,
     *                                  or one holds too little data
     */
    public static ImageTexture upload(MemoryAllocator allocator, CommandPool transferPool, Sampler sampler,
                                      ImageData... layers) {
        if (layers.length == 0) {
            throw new IllegalArgumentException("A texture needs at least one layer.");
        }
        ImageData first = layers[0];
        int layerBytes = first.getWidth() * first.getHeight() * first.getFormat().getBytes();
        for (int i = 0; i < layers.length; i++) {
            ImageData l = layers[i];
            if (l.getBuffer().remaining() < layerBytes) {
                throw new IllegalArgumentException("Layer " + i + " has " + l.getBuffer().remaining()
                        + " bytes of data, but needs " + layerBytes + ".");
            }
            if (l.getWidth() != first.getWidth() || l.getHeight() != first.getHeight()) {
                throw new IllegalArgumentException("Layer " + i + " is " + l.getWidth() + "x" + l.getHeight()
                        + ", but layer 0 is " + first.getWidth() + "x" + first.getHeight() + ".");
            }
            if (l.getFormat() != first.getFormat()) {
                throw new IllegalArgumentException("Layer " + i + " is " + l.getFormat()
                        + ", but layer 0 is " + first.getFormat() + ".");
            }
        }
        ImageInfo info = new ImageInfo(EngineImage.Type.TwoDimensional)
                .setFormat(first.getFormat())
                .setSize(first.getWidth(), first.getHeight(), 1)
                .setArrayLayers(layers.length);
        if (layers.length == 1) {
            return upload(allocator, transferPool, info, first.getBuffer(), sampler);
        }
        ByteBuffer packed = MemoryUtil.memAlloc(layerBytes * layers.length);
        try {
            for (ImageData l : layers) {
                ByteBuffer src = l.getBuffer().duplicate();
                src.limit(src.position() + layerBytes);
                packed.put(src);
            }
            packed.flip();
            return upload(allocator, transferPool, info, packed, sampler);
        } finally {
            MemoryUtil.memFree(packed);
        }
    }

    @Override
    public Sampler getSampler() {
        return sampler;
    }

    @Override
    public ImageView getView() {
        return view;
    }

    @Override
    public EngineImage getImage() {
        return image;
    }

    /**
     * Gets the lifecycle of the image, which destroys the view along with it.
     *
     * @return lifecycle of the image
     */
    @Override
    public ResourceLifecycle getLifecycle() {
        return image.getLifecycle();
    }

}
