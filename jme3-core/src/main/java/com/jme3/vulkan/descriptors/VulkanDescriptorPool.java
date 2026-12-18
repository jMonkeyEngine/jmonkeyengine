package com.jme3.vulkan.descriptors;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.util.ErrorCodes;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.LongBuffer;
import java.util.*;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Vulkan {@link DescriptorPool} that {@link DescriptorSet descriptor sets} are allocated from. The pool lives until it or
 * its device is destroyed; destroying the pool frees every set allocated from it.
 */
public class VulkanDescriptorPool implements DescriptorPool {

    private final LogicalDevice<?> device;
    private final Flag<Create> flags;
    /**
     * {@code VkDescriptorPool} handle.
     */
    private final long object;
    private final ResourceLifecycle lifecycle;

    public VulkanDescriptorPool(LogicalDevice<?> device, int sets, PoolSize... sizes) {
        this(device, sets, Flag.empty(), sizes);
    }

    public VulkanDescriptorPool(LogicalDevice<?> device, int sets, Flag<Create> flags, PoolSize... sizes) {
        this.device = device;
        this.flags = flags;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorPoolCreateInfo create = VkDescriptorPoolCreateInfo.calloc(stack)
                .sType(VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO)
                .pPoolSizes(PoolSize.aggregate(stack, sizes))
                .maxSets(sets)
                .flags(this.flags.bits());
            LongBuffer idBuf = stack.mallocLong(1);
            check(vkCreateDescriptorPool(device.getHandle(), create, null, idBuf),
                    "Failed to create descriptor pool.");
            object = idBuf.get(0);
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        VkDevice deviceHandle = device.getHandle();
        long handle = object;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroyDescriptorPool(deviceHandle, handle, null));
        device.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * @return {@code VkDescriptorPool} handle
     */
    @Override
    public long getHandle() {
        return object;
    }

    /**
     * Allocates a {@link DescriptorSet} for each {@link DescriptorSetLayout} provided.
     *
     * @param layouts layouts to allocate DescriptorSets with
     * @return allocated sets in the same order as {@code layouts}, or {@link Optional#empty()} if the
     * pool ran out of memory
     * @throws RuntimeException if an error occurs allocating the sets from vulkan other than the pool
     * running out of memory
     */
    @Override
    public Optional<DescriptorSet[]> allocateSets(List<DescriptorSetLayout> layouts) {
        if (layouts.isEmpty()) {
            return Optional.of(new DescriptorSet[0]);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer layoutBuf = stack.mallocLong(layouts.size());
            for (DescriptorSetLayout l : layouts) {
                layoutBuf.put(l.getHandle());
            }
            layoutBuf.flip();
            VkDescriptorSetAllocateInfo allocate = VkDescriptorSetAllocateInfo.calloc(stack)
                .sType$Default()
                .descriptorPool(object)
                .pSetLayouts(layoutBuf);
            LongBuffer setBuf = stack.mallocLong(layouts.size());
            int result = vkAllocateDescriptorSets(device.getHandle(), allocate, setBuf);
            if (result == VK_ERROR_OUT_OF_POOL_MEMORY) {
                return Optional.empty();
            }
            if (result != VK_SUCCESS) {
                throw new RuntimeException("Failed to allocate requested descriptor sets (Vulkan returned " + ErrorCodes.findName(result) + ").");
            }
            DescriptorSet[] sets = new DescriptorSet[layouts.size()];
            for (ListIterator<DescriptorSetLayout> it = layouts.listIterator(); it.hasNext();) {
                sets[it.nextIndex()] = new VulkanDescriptorSet(this, it.next(), setBuf.get());
            }
            return Optional.of(sets);
        }
    }

    /**
     * Resets this pool. All allocated descriptor sets are freed.
     */
    @Override
    public void free() {
        vkResetDescriptorPool(device.getHandle(), object, 0);
    }

    /**
     * Frees all descriptor sets in {@code set}. Requires that this pool be created with
     * {@link Create#FreeDescriptorSets}.
     *
     * @param sets sets to free
     * @throws IllegalStateException if this pool was not created with {@link Create#FreeDescriptorSets}
     */
    @Override
    public void free(Collection<DescriptorSet> sets) {
        if (!flags.contains(Create.FreeDescriptorSets)) {
            throw new IllegalStateException("Descriptor pool was not created to free individual sets.");
        }
        // Vulkan requires at least one set to free
        if (sets.isEmpty()) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer setBuf = stack.mallocLong(sets.size());
            for (DescriptorSet s : sets) {
                if (s.getPool() != this) {
                    throw new IllegalArgumentException("Descriptor set not allocated from pool: " + s);
                }
                setBuf.put(s.getHandle());
            }
            vkFreeDescriptorSets(device.getHandle(), object, setBuf.flip());
        }
    }

    @Override
    public Flag<Create> getFlags() {
        return flags;
    }

    public LogicalDevice<?> getDevice() {
        return device;
    }

}
