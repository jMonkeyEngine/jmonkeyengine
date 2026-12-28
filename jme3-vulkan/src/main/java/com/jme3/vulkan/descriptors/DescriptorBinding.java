package com.jme3.vulkan.descriptors;

import com.jme3.descriptors.DescriptorSet;
import com.jme3.descriptors.DescriptorType;
import com.jme3.memory.MemoryTracker;
import com.jme3.memory.ExactMemoryTracker;
import com.jme3.vulkan.VulkanEnums;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

/**
 * Resources of one binding of a descriptor set, which tracks which descriptors changed so only
 * those are written.
 *
 * @param <T> type of the resources
 */
public abstract class DescriptorBinding <T> {

    /** Resource of each descriptor, or null. */
    protected final T[] resources;
    private final DescriptorType type;
    private final MemoryTracker writesNeeded = new ExactMemoryTracker();

    /**
     * Creates a binding, with every descriptor needing a write.
     *
     * @param type descriptor type
     * @param resources resource of each descriptor
     */
    public DescriptorBinding(DescriptorType type, T[] resources) {
        this.type = type;
        this.resources = resources;
        writesNeeded.add(0, resources.length);
    }

    /**
     * Fills write structs for the descriptors needing writes, one struct per contiguous range.
     *
     * @param stack memory stack to allocate on
     * @param write write structs to fill, advanced past those filled
     * @param set descriptor set written to
     * @param binding binding index
     */
    public void populateWriteInfo(MemoryStack stack, VkWriteDescriptorSet.Buffer write, DescriptorSet set, int binding) {
        for (MemoryTracker.Island i : writesNeeded) {
            VkWriteDescriptorSet w = write.get();
            populateElementInfo(stack, w, i.getStart(), i.getSize());
            w.sType$Default()
                .descriptorType(type.getEnum(VulkanEnums.instance))
                .dstArrayElement(i.getStart())
                .descriptorCount(i.getSize())
                .dstSet(set.getHandle())
                .dstBinding(binding);
        }
    }

    /**
     * Fills the resource info of a range of descriptors.
     *
     * @param stack memory stack to allocate on
     * @param write write struct to fill
     * @param start first descriptor
     * @param count number of descriptors
     */
    protected abstract void populateElementInfo(MemoryStack stack, VkWriteDescriptorSet write, int start, int count);

    /**
     * Sets the resource of a descriptor and marks it for writing.
     *
     * @param descriptor descriptor index
     * @param resource resource, or null
     */
    public void set(int descriptor, T resource) {
        resources[descriptor] = resource;
        writesNeeded.add(descriptor, 1);
    }

    /**
     * Marks every descriptor for writing.
     */
    public void setWriteNeeded() {
        writesNeeded.add(0, resources.length);
    }

    /**
     * Marks a descriptor for writing.
     *
     * @param descriptor descriptor index
     */
    public void setWriteNeeded(int descriptor) {
        writesNeeded.add(descriptor, 1);
    }

    /**
     * Marks a range of descriptors for writing.
     *
     * @param firstDescriptor first descriptor index
     * @param descriptorCount number of descriptors
     */
    public void setWriteNeeded(int firstDescriptor, int descriptorCount) {
        writesNeeded.add(firstDescriptor, descriptorCount);
    }

    /**
     * Returns the number of write structs needed.
     *
     * @return contiguous ranges of descriptors needing writes
     */
    public int getDescriptorWritesNeeded() {
        return writesNeeded.getNumIslands();
    }

    /**
     * Returns the resource of a descriptor.
     *
     * @param descriptor descriptor index
     * @return resource, or null
     */
    public T get(int descriptor) {
        return resources[descriptor];
    }

    /**
     * Clears a descriptor's resource.
     *
     * @param descriptor descriptor index
     */
    public void clear(int descriptor) {
        set(descriptor, null);
    }

    /**
     * Returns the number of descriptors.
     *
     * @return descriptor count
     */
    public int getDescriptors() {
        return resources.length;
    }

    /**
     * Returns the descriptor type.
     *
     * @return descriptor type
     */
    public DescriptorType getType() {
        return type;
    }

}
