package com.jme3.vulkan.image;

import com.jme3.image.*;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.pipeline.CompareOp;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures2;
import org.lwjgl.vulkan.VkSamplerCreateInfo;

import java.nio.LongBuffer;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link Sampler}, created from a {@link SamplerInfo} and destroyed along with its device.
 * <p>
 * Settings from the info are interpreted as follows:
 * <ul>
 *     <li>A NaN anisotropy disables anisotropic filtering. Otherwise anisotropy is clamped to the
 *     device's limit, and disabled if the device was not created with the
 *     {@code samplerAnisotropy} feature.</li>
 *     <li>A NaN min LOD is 0 and a NaN max LOD is {@link org.lwjgl.vulkan.VK10#VK_LOD_CLAMP_NONE
 *     unclamped}.</li>
 *     <li>Depth comparison is enabled for every compare op other than {@link CompareOp#Always}.</li>
 * </ul>
 */
public class VulkanSampler implements Sampler {

    private final long handle;
    private final MipmapMode mipmapMode;
    private final FilterMode minFilter, magFilter;
    private final AddressMode[] edgeModes;
    private final float anisotropy;
    private final BorderColor borderColor;
    private final CompareOp compare;
    private final float lodBias, minLod, maxLod;
    private final boolean unnormalizedCoords;
    private final ResourceLifecycle lifecycle;

    /**
     * Creates a sampler, which is destroyed with its device.
     *
     * @param device logical device
     * @param info sampler state
     */
    public VulkanSampler(LogicalDevice<?> device, SamplerInfo info) {
        mipmapMode = info.getMipmapMode();
        minFilter = info.getMinFilter();
        magFilter = info.getMagFilter();
        edgeModes = info.getEdgeModes().clone();
        borderColor = info.getBorderColor();
        compare = info.getCompare();
        lodBias = info.getLodBias();
        minLod = Float.isNaN(info.getMinLod()) ? 0f : info.getMinLod();
        maxLod = Float.isNaN(info.getMaxLod()) ? VK_LOD_CLAMP_NONE : info.getMaxLod();
        unnormalizedCoords = info.isUnnormalizedCoords();
        boolean anisotropySupported = device.getEnabledFeatures().get(VkPhysicalDeviceFeatures2.class, false,
                f -> f.features().samplerAnisotropy());
        if (Float.isNaN(info.getAnisotropy()) || !anisotropySupported) {
            anisotropy = Float.NaN;
        } else {
            anisotropy = Math.min(info.getAnisotropy(), device.getPhysicalLimits().maxSamplerAnisotropy());
        }
        VkDevice vkDevice = device.getHandle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSamplerCreateInfo create = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .minFilter(minFilter.getEnum(VulkanEnums.instance))
                    .magFilter(magFilter.getEnum(VulkanEnums.instance))
                    .mipmapMode(mipmapMode.getEnum(VulkanEnums.instance))
                    .addressModeU(edgeModes[U_AXIS].getEnum(VulkanEnums.instance))
                    .addressModeV(edgeModes[V_AXIS].getEnum(VulkanEnums.instance))
                    .addressModeW(edgeModes[W_AXIS].getEnum(VulkanEnums.instance))
                    .anisotropyEnable(!Float.isNaN(anisotropy))
                    .maxAnisotropy(Float.isNaN(anisotropy) ? 1f : anisotropy)
                    .borderColor(borderColor.getEnum(VulkanEnums.instance))
                    .compareEnable(compare != CompareOp.Always)
                    .compareOp(compare.getEnum(VulkanEnums.instance))
                    .mipLodBias(lodBias)
                    .minLod(minLod)
                    .maxLod(maxLod)
                    .unnormalizedCoordinates(unnormalizedCoords);
            LongBuffer ptr = stack.mallocLong(1);
            check(vkCreateSampler(vkDevice, create, null, ptr), "Failed to create sampler.");
            handle = ptr.get(0);
        }
        long h = handle;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroySampler(vkDevice, h, null));
        device.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    @Override
    public long getHandle() {
        return handle;
    }

    @Override
    public MipmapMode getMipmapMode() {
        return mipmapMode;
    }

    @Override
    public FilterMode getMinFilter() {
        return minFilter;
    }

    @Override
    public FilterMode getMagFilter() {
        return magFilter;
    }

    @Override
    public AddressMode[] getEdgeModes() {
        return edgeModes.clone();
    }

    @Override
    public AddressMode getEdgeModeU() {
        return edgeModes[U_AXIS];
    }

    @Override
    public AddressMode getEdgeModeV() {
        return edgeModes[V_AXIS];
    }

    @Override
    public AddressMode getEdgeModeW() {
        return edgeModes[W_AXIS];
    }

    /**
     * @return anisotropy in effect, or NaN if anisotropic filtering is disabled
     */
    @Override
    public float getAnisotropy() {
        return anisotropy;
    }

    @Override
    public BorderColor getBorderColor() {
        return borderColor;
    }

    @Override
    public CompareOp getCompare() {
        return compare;
    }

    @Override
    public float getLodBias() {
        return lodBias;
    }

    @Override
    public float getMinLod() {
        return minLod;
    }

    @Override
    public float getMaxLod() {
        return maxLod;
    }

    @Override
    public boolean isUnnormalizedCoords() {
        return unnormalizedCoords;
    }

}
