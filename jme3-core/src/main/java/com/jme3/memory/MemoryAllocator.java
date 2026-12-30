package com.jme3.memory;

import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.BufferType;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.image.BufferImageCopy;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.Destructor;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandCycleListener;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageInfo;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Allocates device buffers, images and staging memory.
 */
public interface MemoryAllocator {

    /**
     * Allocates a {@link GpuBuffer} of the given {@code type}, selecting the memory
     * properties and usage pattern appropriate for that kind of buffer.
     *
     * @param type kind of buffer to allocate
     * @param capacity size in bytes
     * @param roles usage roles the buffer must support
     * @return the allocated buffer
     */
    GpuBuffer createBuffer(BufferType type, int capacity, Flag<GpuBuffer.Role> roles);

    /**
     * Allocates an image.
     *
     * @param info image description
     * @return the image
     */
    GpuImage createImage(ImageInfo info);

    /**
     * Allocates temporary host memory to upload data to the device through, by transfers
     * recorded into {@code cmd}, e.g. texels copied to an image with
     * {@link CommandBuffer#cmdCopy(GpuBuffer, GpuImage, BufferImageCopy)}.
     * <p>
     * The returned buffer is a {@link GpuBuffer.Role#TransferSrc transfer source} of at least
     * {@code capacity} bytes, written through its {@link GpuBuffer#cache() cache}, which must be
     * {@link GpuBuffer#flushCache(CommandBuffer) flushed} before {@code cmd} is submitted. Its
     * {@link GpuBuffer#offset() offset} meets the alignment every buffer to image copy requires.
     * <p>
     * The memory belongs to {@code cmd}: it is released once the next submission of {@code cmd}
     * completes on the device, so it lives exactly as long as the transfers reading it need. The
     * caller must not destroy it, nor use it in other command buffers or after that submission.
     * If {@code cmd} is never submitted, the memory is released when the buffer is garbage collected.
     *
     * @param cmd command buffer, being recorded, that records the transfers reading the memory
     * @param capacity number of bytes to allocate
     * @return staging buffer owned by {@code cmd}
     * @throws IllegalStateException if {@code cmd} is not recording
     */
    GpuBuffer allocateStaging(CommandBuffer cmd, int capacity);

    /**
     * Gets the alignment that the offset of a uniform buffer binding must be a multiple of,
     * e.g. for the stride of an array whose elements are each bound as a uniform buffer.
     *
     * @return minimum uniform buffer offset alignment in bytes (a power of 2)
     */
    int getMinUniformOffsetAlignment();

    /**
     * Gets the alignment that the offset of a storage buffer binding must be a multiple of,
     * e.g. for the stride of an array whose elements are each bound as a storage buffer.
     *
     * @return minimum storage buffer offset alignment in bytes (a power of 2)
     */
    int getMinStorageOffsetAlignment();

    /**
     * Destroys {@code resource} once the next submission of {@code cmd} completes on the device,
     * as {@link #allocateStaging(CommandBuffer, int) staging memory} is released.
     *
     * @param cmd command buffer, being recorded, whose next submission uses {@code resource}
     * @param resource resource to destroy, which the caller hands over
     * @param <T> resource type
     * @return {@code resource}
     * @throws IllegalStateException if {@code cmd} is not recording
     */
    static <T extends Destructable> T destroyOnCompletion(CommandBuffer cmd, T resource) {
        if (!cmd.isRecording()) {
            throw new IllegalStateException("Command buffer is not recording.");
        }
        cmd.addListener(new CommandCycleListener() {
            @Override
            public void onCmdSubmit() {}
            @Override
            public void onCmdComplete() {
                // only schedules the destruction, which waits for the recorded device accesses
                resource.destroy();
            }
        });
        return resource;
    }

    /**
     * Binds a struct to new host memory, freed when the memory is garbage collected.
     *
     * @param struct struct to bind
     * @param <T> struct type
     * @return {@code struct}
     */
    static <T extends BufferDescription> T malloc(T struct) {
        ByteBuffer data = MemoryUtil.memAlloc(struct.size());
        struct.bind(new DataBuffer(data));
        Destructor.run(data, () -> MemoryUtil.memFree(data));
        return struct;
    }

    /**
     * Binds a struct to new zeroed host memory, freed when the memory is garbage collected.
     *
     * @param struct struct to bind
     * @param <T> struct type
     * @return {@code struct}
     */
    static <T extends BufferDescription> T calloc(T struct) {
        ByteBuffer data = MemoryUtil.memCalloc(struct.size());
        struct.bind(new DataBuffer(data));
        Destructor.run(data, () -> MemoryUtil.memFree(data));
        return struct;
    }

}
