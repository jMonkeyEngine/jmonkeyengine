package com.jme3.vulkan.descriptors;

import com.jme3.descriptors.BindingLogic;
import com.jme3.descriptors.BufferArtifact;
import com.jme3.descriptors.DescriptorPlaceholders;
import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.GpuBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import java.util.List;

import static org.lwjgl.vulkan.VK10.VK_NULL_HANDLE;
import static org.lwjgl.vulkan.VK10.VK_WHOLE_SIZE;

/**
 * Binds the region of a {@link GpuBuffer} a {@link BufferDescription} describes, for
 * uniform and storage buffer descriptors.
 * <p>
 * The emitted {@link BufferArtifact} holds the buffer's handle, and the description's offset
 * within the buffer added to the buffer's own offset, so a description that is moved to a
 * different buffer or region (e.g. after its buffer grew) is rewritten on the next update.
 * A null description, or one without a buffer, is written as the whole placeholder buffer if
 * one was given, otherwise as a null buffer, which requires the {@code nullDescriptor} feature.
 *
 * @see DescriptorPlaceholders
 */
public class BufferBindingLogic implements BindingLogic<BufferDescription, BufferArtifact> {

    protected final BufferArtifact placeholder;

    /**
     * Creates logic that writes descriptors without a buffer as null buffers.
     */
    public BufferBindingLogic() {
        this(null);
    }

    /**
     * @param placeholder buffer written to descriptors without a buffer, or null to write null buffers
     */
    public BufferBindingLogic(GpuBuffer placeholder) {
        this.placeholder = placeholder != null
                ? new BufferArtifact(placeholder.getHandle(), placeholder.offset(), placeholder.capacity()) : null;
    }

    @Override
    public BufferArtifact emit(BufferDescription value) {
        GpuBuffer b = value != null ? value.getBuffer() : null;
        return b != null ? new BufferArtifact(b.getHandle(), b.offset() + value.offset(), value.size()) : placeholder;
    }

    @Override
    public void populate(MemoryStack stack, VkWriteDescriptorSet write, List<BufferArtifact> artifacts) {
        VkDescriptorBufferInfo.Buffer info = VkDescriptorBufferInfo.calloc(artifacts.size(), stack);
        for (BufferArtifact a : artifacts) {
            if (a != null) {
                info.get().buffer(a.getHandle()).offset(a.getOffset()).range(a.getRange());
            } else {
                // a null buffer must cover the whole size
                info.get().buffer(VK_NULL_HANDLE).offset(0).range(VK_WHOLE_SIZE);
            }
        }
        write.pBufferInfo(info.flip());
    }

}
