package com.jme3.descriptors;

import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.GpuBuffer;
import com.jme3.memory.MemoryAllocator;

/**
 * Binds the region of a {@link GpuBuffer} a {@link BufferDescription} describes, for dynamic
 * uniform and storage buffer descriptors. The descriptor is written with the region's size, but
 * from the start of the buffer; the region's offset within the buffer is the dynamic offset it is
 * bound with. Regions of the same size in the same buffer therefore share what is written to the
 * descriptor, so a set holding one can be bound for any of them.
 * <p>
 * A null description, or one without a buffer, is written as the whole placeholder buffer if one
 * was given, otherwise as a null buffer, and bound at offset 0.
 *
 * @see BufferBindingLogic
 */
public class DynamicBufferBindingLogic extends BufferBindingLogic implements DynamicBindingLogic<BufferDescription, BufferArtifact> {

    private final int alignment;

    /**
     * Creates logic for a binding with dynamic offsets.
     *
     * @param placeholder buffer written to descriptors without a buffer, or null to write null buffers
     * @param alignment alignment in bytes the device requires of dynamic offsets of the binding's
     *                  type, e.g. {@link MemoryAllocator#getMinUniformOffsetAlignment()}
     * @throws IllegalArgumentException if {@code alignment} is less than 1
     */
    public DynamicBufferBindingLogic(GpuBuffer placeholder, int alignment) {
        super(placeholder);
        if (alignment < 1) {
            throw new IllegalArgumentException("Alignment must be at least 1: " + alignment);
        }
        this.alignment = alignment;
    }

    @Override
    public BufferArtifact apply(BufferDescription value) {
        GpuBuffer b = value != null ? value.getBuffer() : null;
        return b != null ? new BufferArtifact(b.getHandle(), b.offset(), value.size()) : placeholder;
    }

    @Override
    public int dynamicOffset(BufferDescription value) {
        if (value == null || value.getBuffer() == null) {
            return 0;
        }
        int offset = value.offset();
        if (offset % alignment != 0) {
            throw new IllegalArgumentException("Dynamic offset " + offset + " is not a multiple of the required alignment of "
                    + alignment + " bytes.");
        }
        return offset;
    }

    /**
     * Returns the alignment of dynamic offsets.
     *
     * @return alignment in bytes required of dynamic offsets
     */
    public int getAlignment() {
        return alignment;
    }

}
