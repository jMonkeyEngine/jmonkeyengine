package com.jme3.vulkan.image;

import com.jme3.asset.AssetKey;
import com.jme3.asset.ktx.KTXData;
import com.jme3.asset.ktx.KTXLoader;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.Commands;
import com.jme3.formats.Format;
import com.jme3.image.BufferImageCopy;
import com.jme3.image.EngineImage;
import com.jme3.image.ImageInfo;
import com.jme3.image.ImageKey;
import com.jme3.math.IntVector;
import com.jme3.buffer.GpuBuffer;
import com.jme3.memory.MemoryAllocator;
import com.jme3.util.BufferUtils;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * Loads KTX and KTX2 textures with libktx and uploads them to new sampled {@link EngineImage}s on
 * the device, in {@link EngineImage.Layout#ShaderReadOnlyOptimal}, owned by the caller. Assets must
 * be loaded with an {@link ImageKey}.
 * <p>
 * Every mip level and array layer of the file is uploaded. Cube maps become cube compatible images
 * of six layers per cube, so {@link com.jme3.image.ImageView.Type#of(EngineImage)} views them as
 * cubes. Three channel 8 bit images are widened to four channels with opaque alpha, as few devices
 * can sample three channel formats.
 * <p>
 * Images are uploaded through the loading thread's {@link Commands command session}, or a
 * temporary command buffer if none is open.
 */
public class VulkanKTXLoader extends KTXLoader<EngineImage> {

    private final MemoryAllocator allocator;

    /**
     * @param allocator allocates the images and the staging memory to upload them through
     */
    public VulkanKTXLoader(MemoryAllocator allocator) {
        this.allocator = Objects.requireNonNull(allocator);
    }

    @Override
    protected boolean isFlipY(AssetKey<?> key) {
        if (!(key instanceof ImageKey)) {
            throw new ClassCastException("Key must be " + ImageKey.class.getName());
        }
        return ((ImageKey) key).isFlip();
    }

    @Override
    protected EngineImage createImage(KTXData data) throws IOException {
        data = widen(data);
        if (data.getFormat().getAspects().isStencil()) {
            throw new IOException("Depth/stencil images cannot be uploaded from one buffer: " + data.getFormat() + ".");
        }
        try (Commands.Session s = Commands.acquire()) {
            return recordUpload(s.get(), data);
        }
    }

    private EngineImage recordUpload(CommandBuffer cmd, KTXData data) {
        ByteBuffer texels = data.getData();
        int size = texels.limit();
        GpuBuffer staging = allocator.allocateStaging(cmd, size);
        MemoryUtil.memCopy(MemoryUtil.memAddress(texels, 0), staging.cache().getAddress(), size);
        staging.flushCache(cmd);

        EngineImage.Type type = data.getDimensions() == 3 ? EngineImage.Type.ThreeDimensional
                : data.getDimensions() == 1 ? EngineImage.Type.OneDemensional : EngineImage.Type.TwoDimensional;
        ImageInfo info = new ImageInfo(type)
                .setSize(data.getWidth(), data.getHeight(), data.getDepth())
                .setFormat(data.getFormat())
                .setMipLevels(data.getMipLevels())
                .setArrayLayers(data.getImageCount())
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(Flag.of(EngineImage.Role.TransferDst, EngineImage.Role.Sampled));
        if (data.isCube()) {
            info.setCubeCompatible();
        }
        EngineImage image = allocator.createImage(info);
        try {
            // the images of a level are consecutive and tightly packed, as Vulkan reads layers
            BufferImageCopy copy = new BufferImageCopy();
            Flag<EngineImage.Aspect> aspect = data.getFormat().getAspects().getImageAspect();
            for (int level = 0; level < data.getMipLevels(); level++) {
                copy.add(data.getLevelOffset(level), IntVector.ZERO,
                        new IntVector(data.getWidth(level), data.getHeight(level), data.getDepth(level)),
                        level, 0, data.getImageCount(), aspect);
            }
            image.transitionLayout(cmd, EngineImage.Layout.TransferDstOptimal);
            cmd.cmdCopy(staging, image, copy);
            image.transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
        } catch (RuntimeException e) {
            image.destroy();
            throw e;
        }
        return image;
    }

    /**
     * Widens three channel 8 bit texels to four channels with opaque alpha.
     */
    private static KTXData widen(KTXData data) {
        Format wide;
        switch (data.getFormat()) {
            case RGB8_UNorm: wide = Format.RGBA8_UNorm; break;
            case RGB8_SRGB: wide = Format.RGBA8_SRGB; break;
            case BGR8_SRGB: wide = Format.BGRA8_SRGB; break;
            default: return data;
        }
        ByteBuffer in = data.getData();
        int texels = in.limit() / 3;
        ByteBuffer out = BufferUtils.createByteBuffer(texels * 4);
        for (int i = 0; i < texels; i++) {
            out.put(in.get(i * 3)).put(in.get(i * 3 + 1)).put(in.get(i * 3 + 2)).put((byte) 0xFF);
        }
        out.flip();
        int levels = data.getMipLevels();
        int[] offsets = new int[levels], sizes = new int[levels];
        for (int level = 0; level < levels; level++) {
            offsets[level] = data.getLevelOffset(level) / 3 * 4;
            sizes[level] = data.getImageSize(level) / 3 * 4;
        }
        return new KTXData(wide, data.getDimensions(), data.getWidth(), data.getHeight(), data.getDepth(), levels,
                data.getLayers(), data.getFaces(), data.isArray(), out, offsets, sizes);
    }

}
