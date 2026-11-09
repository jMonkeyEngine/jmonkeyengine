package com.jme3.vulkan.descriptors;

import com.jme3.texture.Texture;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import org.lwjgl.vulkan.VkDescriptorImageInfo;

public class ImageDescriptor {

    private final ImageView<?> view;
    private final Sampler sampler;
    private final EngineImage.Layout layout;

    public ImageDescriptor(Texture texture, EngineImage.Layout layout) {
        this(texture.getView(), texture.getSampler(), layout);
    }

    public ImageDescriptor(ImageView<?> view, Sampler sampler, EngineImage.Layout layout) {
        this.view = view;
        this.sampler = sampler;
        this.layout = layout;
    }

    public void fillDescriptorInfo(VkDescriptorImageInfo info) {
        info.imageView(view.getHandle())
                .sampler(sampler.getHandle())
                .imageLayout(layout.getEnum());
    }

    public ImageView<?> getView() {
        return view;
    }

    public Sampler getSampler() {
        return sampler;
    }

    public EngineImage.Layout getLayout() {
        return layout;
    }

}
