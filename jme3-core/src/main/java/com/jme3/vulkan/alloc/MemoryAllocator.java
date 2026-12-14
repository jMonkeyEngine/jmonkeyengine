package com.jme3.vulkan.alloc;

import com.jme3.util.destruction.Destructor;
import com.jme3.vulkan.buffer.BufferDescription;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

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

    EngineImage createImage(ImageInfo info);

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

    static <T extends BufferDescription> T malloc(T struct) {
        ByteBuffer data = MemoryUtil.memAlloc(struct.size());
        struct.bind(new DataBuffer(data));
        Destructor.run(data, () -> MemoryUtil.memFree(data));
        return struct;
    }

    static <T extends BufferDescription> T calloc(T struct) {
        ByteBuffer data = MemoryUtil.memCalloc(struct.size());
        struct.bind(new DataBuffer(data));
        Destructor.run(data, () -> MemoryUtil.memFree(data));
        return struct;
    }

}
