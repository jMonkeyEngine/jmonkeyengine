package com.jme3.vulkan.pipeline.framebuffer;

import com.jme3.math.ColorRGBA;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.pipeline.graphics.ColorBlendAttachment;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;

public class RenderTarget {

    private final Flag<EngineImage.Aspect> aspects;
    private final ColorBlendAttachment colorBlend = new ColorBlendAttachment(false);
    private final ColorRGBA clearColor = new ColorRGBA(0, 0, 0, 0);
    private ImageView view;
    private EngineImage.Layout layout;
    private float clearDepth = 1f;
    private int clearStencil = 0;

    public static RenderTarget createColorTarget(ImageView view) {
        return new RenderTarget(view, EngineImage.Aspect.Color, EngineImage.Layout.ColorAttachmentOptimal);
    }

    public static RenderTarget createDepthTarget(ImageView view) {
        return new RenderTarget(view, EngineImage.Aspect.Depth, EngineImage.Layout.DepthStencilAttachmentOptimal);
    }

    public static RenderTarget createDepthStencilTarget(ImageView view) {
        return new RenderTarget(view, EngineImage.Aspect.DepthStencil, EngineImage.Layout.DepthStencilAttachmentOptimal);
    }

    public RenderTarget(ImageView view, Flag<EngineImage.Aspect> aspects, EngineImage.Layout layout) {
        this.aspects = aspects;
        this.layout = layout;
        setView(view);
    }

    public VkRenderingAttachmentInfo populate(VkRenderingAttachmentInfo attachment, EngineImage.Load load, EngineImage.Store store) {
        attachment.imageView(view.getHandle()).imageLayout(layout.getEnum());
        attachment.loadOp(load.getEnum(VulkanEnums.instance)).storeOp(store.getEnum(VulkanEnums.instance));
        if (aspects.containsAny(EngineImage.Aspect.Color)) {
            attachment.clearValue().color().float32()
                    .put(clearColor.r).put(clearColor.g).put(clearColor.b).put(clearColor.a)
                    .flip();
        }
        if (aspects.containsAny(EngineImage.Aspect.DepthStencil)) {
            attachment.clearValue().depthStencil().set(clearDepth, clearStencil);
        }
        return attachment;
    }

    public void transitionLayout(CommandBuffer cmd) {
        view.getImage().transitionLayout(cmd, layout);
    }

    public void setView(ImageView view) {
        this.view = view;
    }

    public ImageView getView() {
        return view;
    }

    public Format getFormat() {
        return view.getImage().getFormat();
    }

    public void setLayout(EngineImage.Layout layout) {
        this.layout = layout;
    }

    public void setClearDepth(float clearDepth) {
        this.clearDepth = clearDepth;
    }

    public void setClearStencil(int clearStencil) {
        this.clearStencil = clearStencil;
    }

    public EngineImage getImage() {
        return view.getImage();
    }

    public Flag<EngineImage.Role> getRoles() {
        return view.getImage().getRoles();
    }

    public Flag<EngineImage.Aspect> getAspects() {
        return aspects;
    }

    public EngineImage.Layout getLayout() {
        return layout;
    }

    public ColorBlendAttachment getColorBlend() {
        return colorBlend;
    }

    public ColorRGBA getClearColor() {
        return clearColor;
    }

    public float getClearDepth() {
        return clearDepth;
    }

    public int getClearStencil() {
        return clearStencil;
    }

    public int getWidth() {
        return view.getImage().getSize().x;
    }

    public int getHeight() {
        return view.getImage().getSize().y;
    }

}
