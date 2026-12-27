package com.jme3.descriptors;

import com.jme3.descriptors.BindingLogic;

/**
 * {@link BindingLogic} of a binding with dynamic offsets, such as a
 * {@link DescriptorType#UniformBufferDynamic dynamic uniform buffer}. Part of where a resource
 * lies is not written to the descriptor but given as a dynamic offset each time the set is bound,
 * so resources that differ only in that offset emit equal artifacts: assigning one in place of
 * another leaves the set as it is written, and only shifts where the set reads when it is next
 * bound.
 *
 * @param <E> resource type
 * @param <T> artifact type
 */
public interface DynamicBindingLogic<E, T> extends BindingLogic<E, T> {

    /**
     * Gets the dynamic offset to bind {@code value} with: the part of its location that the
     * artifact {@link #emit emitted} for it leaves out.
     *
     * @param value resource assigned to the descriptor, or null
     * @return dynamic offset in bytes, 0 for a resource written whole, e.g. a placeholder
     * @throws IllegalArgumentException if the offset is not aligned as the device requires
     */
    int dynamicOffset(E value);

}
