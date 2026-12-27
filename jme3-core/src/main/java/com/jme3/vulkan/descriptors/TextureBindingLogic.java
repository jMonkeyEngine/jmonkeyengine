package com.jme3.vulkan.descriptors;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.descriptors.BindingLogic;
import com.jme3.descriptors.DescriptorPlaceholders;
import com.jme3.descriptors.ImageArtifact;
import com.jme3.texture.Texture;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import java.util.List;

import static org.lwjgl.vulkan.VK10.VK_IMAGE_LAYOUT_UNDEFINED;
import static org.lwjgl.vulkan.VK10.VK_NULL_HANDLE;

/**
 * Binds the view, sampler and current layout of a {@link Texture}, for combined image sampler
 * descriptors. A null texture is written as the placeholder texture if one was given, otherwise
 * as a null view and sampler.
 *
 * @see DescriptorPlaceholders
 */
public class TextureBindingLogic implements BindingLogic<Texture, ImageArtifact> {

    private final Texture placeholder;

    /**
     * Creates logic that writes descriptors without a texture as null views and samplers.
     */
    public TextureBindingLogic() {
        this(null);
    }

    /**
     * @param placeholder texture written to descriptors without a texture, or null to write nulls
     */
    public TextureBindingLogic(Texture placeholder) {
        this.placeholder = placeholder;
    }

    @Override
    public ImageArtifact emit(Texture texture) {
        if (texture == null) {
            texture = placeholder;
        }
        return texture != null ? new ImageArtifact(texture.getView().getHandle(), texture.getSampler().getHandle(),
                texture.getImage().getLayout().getEnum(VulkanEnums.instance)) : null;
    }

    @Override
    public void populate(MemoryStack stack, VkWriteDescriptorSet write, List<ImageArtifact> artifacts) {
        VkDescriptorImageInfo.Buffer info = VkDescriptorImageInfo.calloc(artifacts.size(), stack);
        for (ImageArtifact a : artifacts) {
            if (a != null) {
                info.get().imageView(a.getView()).sampler(a.getSampler()).imageLayout(a.getLayout());
            } else {
                info.get().imageView(VK_NULL_HANDLE).sampler(VK_NULL_HANDLE).imageLayout(VK_IMAGE_LAYOUT_UNDEFINED);
            }
        }
        write.pImageInfo(info.flip());
    }

}
