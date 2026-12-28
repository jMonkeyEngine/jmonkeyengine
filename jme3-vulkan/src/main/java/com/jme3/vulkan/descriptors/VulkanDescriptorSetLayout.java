package com.jme3.vulkan.descriptors;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;

import java.nio.LongBuffer;
import java.util.Map;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link DescriptorSetLayout}, created by its {@link #build(LogicalDevice) builder}. The
 * layout lives until it or its device is destroyed.
 */
public class VulkanDescriptorSetLayout implements DescriptorSetLayout {

    private final Map<Integer, Binding> bindings;
    private final long handle;
    private final ResourceLifecycle lifecycle;

    private VulkanDescriptorSetLayout(LogicalDevice<?> device, Map<Integer, Binding> bindings) {
        this.bindings = bindings;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer layoutBindings = VkDescriptorSetLayoutBinding.calloc(bindings.size(), stack);
            for (Map.Entry<Integer, Binding> e : bindings.entrySet()) {
                layoutBindings.get()
                        .binding(e.getKey())
                        .descriptorType(e.getValue().getType().getEnum(VulkanEnums.instance))
                        .descriptorCount(e.getValue().getDescriptors())
                        .stageFlags(VulkanEnums.instance.getShaderStageFlag(e.getValue().getStages()));
            }
            VkDescriptorSetLayoutCreateInfo create = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .pBindings(layoutBindings.flip());
            LongBuffer idBuf = stack.mallocLong(1);
            check(vkCreateDescriptorSetLayout(device.getHandle(), create, null, idBuf),
                    "Failed to create descriptor set layout.");
            handle = idBuf.get(0);
        }
        // the destroyer must not reference the layout, or the leak backstop could never see it
        VkDevice deviceHandle = device.getHandle();
        long h = handle;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroyDescriptorSetLayout(deviceHandle, h, null));
        device.getLifecycle().addDependent(lifecycle);
    }

    /**
     * @return {@code VkDescriptorSetLayout} handle
     */
    @Override
    public long getHandle() {
        return handle;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    @Override
    public Map<Integer, Binding> getBindings() {
        return bindings;
    }

    /**
     * Creates a builder of layouts on a device.
     *
     * @param device logical device
     * @return layout builder
     */
    public static Builder build(LogicalDevice<?> device) {
        return new AbstractBuilder() {
            @Override
            protected DescriptorSetLayout create(Map<Integer, Binding> bindings) {
                return new VulkanDescriptorSetLayout(device, bindings);
            }
        };
    }

}
