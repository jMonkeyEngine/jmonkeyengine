package com.jme3.vulkan.descriptors;

import com.jme3.descriptors.AbstractDescriptorSet;
import com.jme3.descriptors.BindingLogic;
import com.jme3.descriptors.BufferArtifact;
import com.jme3.descriptors.DescriptorSet;
import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.descriptors.DescriptorType;
import com.jme3.descriptors.ImageArtifact;
import com.jme3.vulkan.VulkanEnums;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link DescriptorSet}, allocated from a {@link VulkanDescriptorPool}. Changed descriptors
 * are written according to their artifacts: {@link BufferArtifact buffer artifacts} for buffer
 * descriptor types and {@link ImageArtifact image artifacts} for image descriptor types. A null
 * artifact is written as a null resource, which requires the {@code nullDescriptor} feature.
 */
public class VulkanDescriptorSet extends AbstractDescriptorSet {

    private final long handle;
    private final Collection<Write> writes = new ArrayList<>();

    /**
     * Wraps an allocated descriptor set.
     *
     * @param pool pool the set was allocated from
     * @param layout layout of the set
     * @param id {@code VkDescriptorSet} handle
     */
    public VulkanDescriptorSet(VulkanDescriptorPool pool, DescriptorSetLayout layout, long id) {
        super(pool, layout);
        this.handle = id;
    }

    @Override
    protected <T> void write(int binding, int start, BindingLogic<Object, T> logic, List<T> artifacts, List<Object> values) {
        writes.add(new Write(binding, start, artifacts));
    }

    @Override
    protected void flushWrites() {
        if (writes.isEmpty()) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkWriteDescriptorSet.Buffer vkWrites = VkWriteDescriptorSet.calloc(writes.size(), stack);
            for (Write w : writes) {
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
    private class Write {

        private final int binding, start;
        private final List<?> artifacts;

        private Write(int binding, int start, List<?> artifacts) {
            this.binding = binding;
            this.start = start;
            this.artifacts = artifacts;
        }

        private void populate(MemoryStack stack, VkWriteDescriptorSet write) {
            DescriptorType type = getLayout().getBindings().get(binding).getType();
            switch (type) {
                case UniformBuffer:
                case UniformBufferDynamic:
                case StorageBuffer:
                case StorageBufferDynamic:
                    write.pBufferInfo(bufferInfo(stack));
                    break;
                case CombinedImageSampler:
                case Sampler:
                case SampledImage:
                case StorageImage:
                case InputAttachment:
                    write.pImageInfo(imageInfo(stack));
                    break;
                default:
                    throw new UnsupportedOperationException("Writing " + type + " descriptors is not supported.");
            }
            write.sType$Default()
                    .descriptorType(type.getEnum(VulkanEnums.instance))
                    .dstSet(handle)
                    .dstBinding(binding)
                    .dstArrayElement(start)
                    .descriptorCount(artifacts.size());
        }

        private VkDescriptorBufferInfo.Buffer bufferInfo(MemoryStack stack) {
            VkDescriptorBufferInfo.Buffer info = VkDescriptorBufferInfo.calloc(artifacts.size(), stack);
            for (Object o : artifacts) {
                if (o == null) {
                    // a null buffer must cover the whole size
                    info.get().buffer(VK_NULL_HANDLE).offset(0).range(VK_WHOLE_SIZE);
                } else if (o instanceof BufferArtifact) {
                    BufferArtifact a = (BufferArtifact)o;
                    info.get().buffer(a.getHandle()).offset(a.getOffset()).range(a.getRange());
                } else {
                    throw new IllegalArgumentException("Binding " + binding + " expects buffer artifacts, got " + o.getClass().getName() + ".");
                }
            }
            return info.flip();
        }

        private VkDescriptorImageInfo.Buffer imageInfo(MemoryStack stack) {
            VkDescriptorImageInfo.Buffer info = VkDescriptorImageInfo.calloc(artifacts.size(), stack);
            for (Object o : artifacts) {
                if (o == null) {
                    info.get().imageView(VK_NULL_HANDLE).sampler(VK_NULL_HANDLE).imageLayout(VK_IMAGE_LAYOUT_UNDEFINED);
                } else if (o instanceof ImageArtifact) {
                    ImageArtifact a = (ImageArtifact)o;
                    info.get().imageView(a.getView()).sampler(a.getSampler())
                            .imageLayout(a.getLayout().getEnum(VulkanEnums.instance));
                } else {
                    throw new IllegalArgumentException("Binding " + binding + " expects image artifacts, got " + o.getClass().getName() + ".");
                }
            }
            return info.flip();
        }

    }

}
