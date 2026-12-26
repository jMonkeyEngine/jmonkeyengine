package com.jme3.vulkan.descriptors;

import com.jme3.backend.Engine;
import com.jme3.texture.Texture;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.buffer.BufferDescription;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ImageData;
import com.jme3.vulkan.images.ImageUploader;
import com.jme3.vulkan.images.newimage.BasicTexture;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.images.newimage.SamplerInfo;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Placeholder resources written to descriptors that no real resource was supplied for, so that
 * every descriptor of a bound set is valid without the device's {@code nullDescriptor} feature.
 * Shaders are expected not to read a placeholder in any meaningful way, e.g. a global disabled by a
 * specialization constant, but reading one is still well defined:
 * <ul>
 *     <li>uniform and storage buffers read zeros from a {@value #BUFFER_SIZE} byte buffer;</li>
 *     <li>combined image samplers sample opaque white from a 1x1 texture.</li>
 * </ul>
 * The placeholders are substituted by the {@link #buffers() buffer} and {@link #textures() texture}
 * binding logic, which descriptor set layouts should use instead of {@link BindingLogic#BUFFER}
 * and {@link BindingLogic#TEXTURE}.
 * <p>
 * Owned by an {@link Engine}, which creates the placeholders and destroys them with itself.
 */
public class DescriptorPlaceholders {

    /**
     * Size in bytes of the placeholder buffer, larger than the blocks shaders typically declare.
     */
    public static final int BUFFER_SIZE = 1024;

    private final GpuBuffer buffer;
    private final EngineImage image;
    private final ImageView view;
    private final Sampler sampler;
    private final Texture texture;
    private final BindingLogic<BufferDescription, BufferArtifact> bufferLogic;
    private final DynamicBufferBindingLogic dynamicUniformLogic, dynamicStorageLogic;
    private final BindingLogic<Texture, ImageArtifact> textureLogic;

    /**
     * Creates the placeholders, waiting until the placeholder texture is uploaded.
     *
     * @param engine engine to create the placeholders with
     */
    public DescriptorPlaceholders(Engine engine) {
        buffer = engine.createBuffer(BufferType.Dynamic, BUFFER_SIZE,
                Flag.of(GpuBuffer.Role.Uniform, GpuBuffer.Role.Storage));
        MemoryUtil.memSet(buffer.cache().getAddress(), 0, BUFFER_SIZE);

        ByteBuffer white = MemoryUtil.memAlloc(4);
        // a session of its own, as engines create the placeholders before Commands has temporary pools
        CommandPool pool = engine.createCommandPool(Engine.Queue.Graphics, Flag.of(CommandPool.Create.Transient));
        try {
            white.put(0, (byte)0xFF).put(1, (byte)0xFF).put(2, (byte)0xFF).put(3, (byte)0xFF);
            CommandBuffer cmd = pool.allocate(CommandBuffer.Level.Primary);
            cmd.beginRecording();
            try (Commands.Session s = Commands.start(cmd)) {
                image = ImageUploader.upload(engine, new ImageData(white, 1, 1, Format.RGBA8_UNorm));
                buffer.flushCache(cmd);
            } finally {
                cmd.endRecording();
            }
            cmd.submit();
            cmd.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
        } finally {
            pool.destroy();
            MemoryUtil.memFree(white);
        }
        view = engine.createImageView(image);
        sampler = engine.createSampler(new SamplerInfo());
        texture = new BasicTexture(view, sampler);

        bufferLogic = new BufferBindingLogic(buffer);
        dynamicUniformLogic = new DynamicBufferBindingLogic(buffer, engine.getMinUniformOffsetAlignment());
        dynamicStorageLogic = new DynamicBufferBindingLogic(buffer, engine.getMinStorageOffsetAlignment());
        textureLogic = new TextureBindingLogic(texture);
    }

    /**
     * @return zero-filled buffer usable as a uniform or storage buffer
     */
    public GpuBuffer getBuffer() {
        return buffer;
    }

    /**
     * @return 1x1 opaque white texture in {@link EngineImage.Layout#ShaderReadOnlyOptimal}
     */
    public Texture getTexture() {
        return texture;
    }

    /**
     * Gets the logic for uniform and storage buffer bindings, which writes {@link #getBuffer()}
     * for descriptors without a buffer.
     *
     * @return buffer binding logic
     */
    public BindingLogic<BufferDescription, BufferArtifact> buffers() {
        return bufferLogic;
    }

    /**
     * Gets the logic for dynamic uniform buffer bindings, which writes {@link #getBuffer()} for
     * descriptors without a buffer and requires dynamic offsets aligned to the device's minimum
     * uniform buffer offset alignment.
     *
     * @return dynamic uniform buffer binding logic
     */
    public DynamicBufferBindingLogic dynamicUniformBuffers() {
        return dynamicUniformLogic;
    }

    /**
     * Gets the logic for dynamic storage buffer bindings, which writes {@link #getBuffer()} for
     * descriptors without a buffer and requires dynamic offsets aligned to the device's minimum
     * storage buffer offset alignment.
     *
     * @return dynamic storage buffer binding logic
     */
    public DynamicBufferBindingLogic dynamicStorageBuffers() {
        return dynamicStorageLogic;
    }

    /**
     * Gets the logic for combined image sampler bindings, which writes {@link #getTexture()}
     * for descriptors without a texture.
     *
     * @return texture binding logic
     */
    public BindingLogic<Texture, ImageArtifact> textures() {
        return textureLogic;
    }

    /**
     * Destroys the placeholders. Descriptor sets still referencing them must not be used afterward.
     */
    public void destroy() {
        sampler.destroy();
        view.destroy();
        image.destroy();
        buffer.destroy();
    }

}
