package com.jme3.pipeline.fbo;

import com.jme3.commands.CommandBuffer;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;
import com.jme3.math.ColorRGBA;
import com.jme3.pipeline.graphics.ColorBlendAttachment;
import com.jme3.util.Flag;

public class RenderTarget {

    private final Flag<GpuImage.Aspect> aspects;
    private final ColorBlendAttachment colorBlend = new ColorBlendAttachment(false);
    private final ColorRGBA clearColor = new ColorRGBA(0, 0, 0, 0);
    private ImageView view;
    private GpuImage.Layout layout;
    private float clearDepth = 1f;
    private int clearStencil = 0;

    public static RenderTarget createColorTarget(ImageView view) {
        return new RenderTarget(view, GpuImage.Aspect.Color, GpuImage.Layout.ColorAttachmentOptimal);
    }

    public static RenderTarget createDepthTarget(ImageView view) {
        return new RenderTarget(view, GpuImage.Aspect.Depth, GpuImage.Layout.DepthStencilAttachmentOptimal);
    }

    public static RenderTarget createDepthStencilTarget(ImageView view) {
        return new RenderTarget(view, GpuImage.Aspect.DepthStencil, GpuImage.Layout.DepthStencilAttachmentOptimal);
    }

    public RenderTarget(ImageView view, Flag<GpuImage.Aspect> aspects, GpuImage.Layout layout) {
        this.aspects = aspects;
        this.layout = layout;
        setView(view);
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

    public void setLayout(GpuImage.Layout layout) {
        this.layout = layout;
    }

    public void setClearDepth(float clearDepth) {
        this.clearDepth = clearDepth;
    }

    public void setClearStencil(int clearStencil) {
        this.clearStencil = clearStencil;
    }

    public GpuImage getImage() {
        return view.getImage();
    }

    public Flag<GpuImage.Role> getRoles() {
        return view.getImage().getRoles();
    }

    public Flag<GpuImage.Aspect> getAspects() {
        return aspects;
    }

    public GpuImage.Layout getLayout() {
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
