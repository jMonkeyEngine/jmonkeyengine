package com.jme3.descriptors;

import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.GpuBuffer;

/**
 * Binds the region of a {@link GpuBuffer} a {@link BufferDescription} describes, for
 * uniform and storage buffer descriptors.
 * <p>
 * The emitted {@link BufferArtifact} holds the buffer's handle, and the description's offset
 * within the buffer added to the buffer's own offset, so a description that is moved to a
 * different buffer or region (e.g. after its buffer grew) is rewritten on the next update.
 * A null description, or one without a buffer, is written as the whole placeholder buffer if
 * one was given, otherwise as a null artifact, which backends write as a null buffer (on Vulkan,
 * this requires the {@code nullDescriptor} feature).
 *
 * @see DescriptorPlaceholders
 */
public class BufferBindingLogic implements BindingLogic<BufferDescription, BufferArtifact> {

    /** Artifact written to descriptors without a buffer, or null to write null buffers. */
    protected final BufferArtifact placeholder;

    /**
     * Creates logic that writes descriptors without a buffer as null buffers.
     */
    public BufferBindingLogic() {
        this(null);
    }

    /**
     * Creates logic writing a placeholder to descriptors without a buffer.
     *
     * @param placeholder buffer written to descriptors without a buffer, or null to write null buffers
     */
    public BufferBindingLogic(GpuBuffer placeholder) {
        this.placeholder = placeholder != null
                ? new BufferArtifact(placeholder.getHandle(), placeholder.offset(), placeholder.capacity()) : null;
    }

    @Override
    public BufferArtifact apply(BufferDescription value) {
        GpuBuffer b = value != null ? value.getBuffer() : null;
        return b != null ? new BufferArtifact(b.getHandle(), b.offset() + value.offset(), value.size()) : placeholder;
    }

}
