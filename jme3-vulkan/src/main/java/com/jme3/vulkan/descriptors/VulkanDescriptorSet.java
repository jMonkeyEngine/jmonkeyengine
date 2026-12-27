package com.jme3.vulkan.descriptors;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.descriptors.AbstractDescriptorSet;
import com.jme3.descriptors.BindingLogic;
import com.jme3.descriptors.DescriptorSet;
import com.jme3.descriptors.DescriptorSetLayout;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.lwjgl.vulkan.VK10.vkUpdateDescriptorSets;

/**
 * Vulkan {@link DescriptorSet}, allocated from a {@link VulkanDescriptorPool}.
 */
public class VulkanDescriptorSet extends AbstractDescriptorSet {

    private final long handle;
    private final Collection<Write<?>> writes = new ArrayList<>();

    public VulkanDescriptorSet(VulkanDescriptorPool pool, DescriptorSetLayout layout, long id) {
        super(pool, layout);
        this.handle = id;
    }

    @Override
    protected <T> void write(int binding, int start, BindingLogic<Object, T> logic, List<T> artifacts, List<Object> values) {
        writes.add(new Write<>(binding, start, logic, artifacts));
    }

    @Override
    protected void flushWrites() {
        if (writes.isEmpty()) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkWriteDescriptorSet.Buffer vkWrites = VkWriteDescriptorSet.calloc(writes.size(), stack);
            for (Write<?> w : writes) {
                w.populate(stack, vkWrites.get());
            }
            vkUpdateDescriptorSets(getPool().getDevice().getHandle(), vkWrites.flip(), null);
        } finally {
            writes.clear();
        }
    }

    @Override
    public long getHandle() {
        return handle;
    }

    @Override
    public VulkanDescriptorPool getPool() {
        return (VulkanDescriptorPool)super.getPool();
    }

    /**
     * Run of consecutive changed descriptors within one binding.
     */
    private class Write <T> {

        private final int binding, start;
        private final BindingLogic<Object, T> logic;
        private final List<T> artifacts;

        private Write(int binding, int start, BindingLogic<Object, T> logic, List<T> artifacts) {
            this.binding = binding;
            this.start = start;
            this.logic = logic;
            this.artifacts = artifacts;
        }

        private void populate(MemoryStack stack, VkWriteDescriptorSet write) {
            logic.populate(stack, write, artifacts);
            write.sType$Default()
                    .descriptorType(getLayout().getBindings().get(binding).getType().getEnum(VulkanEnums.instance))
                    .dstSet(handle)
                    .dstBinding(binding)
                    .dstArrayElement(start)
                    .descriptorCount(artifacts.size());
        }

    }

}
