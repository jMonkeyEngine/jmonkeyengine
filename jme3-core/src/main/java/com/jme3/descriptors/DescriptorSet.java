package com.jme3.descriptors;

import java.util.Arrays;
import java.util.Collection;

/**
 * A set of descriptors allocated from a {@link DescriptorPool}, following a
 * {@link DescriptorSetLayout}. Resources are assigned to its bindings on the host, and written to
 * the device by {@link #update()}.
 *
 * @see AbstractDescriptorSet
 */
public interface DescriptorSet {

    /**
     * Assigns a resource to the first descriptor of a binding.
     *
     * @param binding binding slot
     * @param value resource
     */
    default void set(int binding, Object value) {
        set(binding, 0, value);
    }

    /**
     * Assigns a resource to a descriptor of a binding.
     *
     * @param binding binding slot
     * @param element descriptor index within the binding
     * @param value resource
     */
    void set(int binding, int element, Object value);

    /**
     * Assigns resources to consecutive descriptors of a binding.
     *
     * @param binding binding slot
     * @param firstElement index of the first descriptor
     * @param values resources
     */
    void set(int binding, int firstElement, Collection<Object> values);

    /**
     * Assigns resources to consecutive descriptors of a binding.
     *
     * @param binding binding slot
     * @param firstElement index of the first descriptor
     * @param values resources
     */
    default void set(int binding, int firstElement, Object... values) {
        set(binding, firstElement, Arrays.asList(values));
    }

    /**
     * Writes the descriptors whose resources changed to the device.
     */
    void update();

    /**
     * Tests whether an update is needed.
     *
     * @return true if {@link #update()} would write any descriptor
     */
    boolean updateNeeded();

    /**
     * Gets the number of dynamic offsets this set is bound with: one per descriptor of each
     * binding whose type has {@link DescriptorType#isDynamicOffsets() dynamic offsets}.
     *
     * @return number of dynamic offsets
     */
    int getDynamicOffsetCount();

    /**
     * Gets the index of the first dynamic offset of {@code binding} among this set's
     * {@link #getDynamicOffsets dynamic offsets}, which are ordered by binding number, then by
     * descriptor.
     *
     * @param binding binding slot
     * @return index of the binding's first dynamic offset, or -1 if the binding has none
     */
    int getDynamicOffsetIndex(int binding);

    /**
     * Writes the dynamic offset of each descriptor that has one into {@code store}, ordered by
     * binding number, then by descriptor, as their bindings' {@link DynamicBindingLogic logic}
     * derives them from the resources currently assigned. Command buffers call this when the set
     * is bound, so a set can be bound for several draws at different offsets.
     *
     * @param store array to write {@link #getDynamicOffsetCount()} offsets into
     * @param start index in {@code store} to write the first offset at
     * @throws IllegalArgumentException if an assigned resource's offset is not aligned as the
     *                                  device requires
     */
    void getDynamicOffsets(int[] store, int start);

    /**
     * Copies the resources assigned to this set into {@code target}, replacing every resource
     * assigned to {@code target}. Only host-side state is changed: what is currently written to
     * {@code target} on the device is kept, so {@code target}'s next {@link #update()} writes only
     * the descriptors that differ.
     *
     * @param target set to copy resources into, of the same layout
     * @throws IllegalArgumentException if {@code target} has a different layout
     */
    void copyResourcesTo(DescriptorSet target);

    /**
     * Frees this descriptor set. If multiple descriptor sets from the same {@link DescriptorPool}
     * need to be reset at once, it is recommended to use {@link DescriptorPool#free(Collection)}
     * instead.
     */
    default void free() {
        getPool().free(java.util.Collections.singleton(this));
    }

    /**
     * Returns the native handle.
     *
     * @return native set handle, or 0 if the graphics API has no such object
     */
    long getHandle();

    /**
     * Returns the pool the set was allocated from.
     *
     * @return pool
     */
    DescriptorPool getPool();

    /**
     * Returns the layout.
     *
     * @return layout
     */
    DescriptorSetLayout getLayout();

}
