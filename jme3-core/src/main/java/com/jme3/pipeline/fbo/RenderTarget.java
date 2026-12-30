package com.jme3.pipeline.fbo;

import com.jme3.commands.CommandBuffer;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;
import com.jme3.math.ColorRGBA;
import com.jme3.pipeline.graphics.ColorBlendAttachment;
import com.jme3.util.Flag;

/**
 * Image view rendered to by a {@link FrameBuffer}, with the aspects and layout it is rendered in.
 */
public class RenderTarget {

    private final Flag<GpuImage.Aspect> aspects;
    private final ColorBlendAttachment colorBlend = new ColorBlendAttachment(false);
    private final ColorRGBA clearColor = new ColorRGBA(0, 0, 0, 0);
    private ImageView view;
    private GpuImage.Layout layout;
    private float clearDepth = 1f;
    private int clearStencil = 0;

    /**
     * Creates a color target.
     *
     * @param view view to render to
     * @return target
     */
    public static RenderTarget color(ImageView view) {
        return new RenderTarget(view, GpuImage.Aspect.Color, GpuImage.Layout.ColorAttachmentOptimal);
    }

    /**
     * Creates a depth target.
     *
     * @param view view to render to
     * @return target
     */
    public static RenderTarget depth(ImageView view) {
        return new RenderTarget(view, GpuImage.Aspect.Depth, GpuImage.Layout.DepthStencilAttachmentOptimal);
    }

    /**
     * Creates a depth/stencil target.
     *
     * @param view view to render to
     * @return target
     */
    public static RenderTarget depthStencil(ImageView view) {
        return new RenderTarget(view, GpuImage.Aspect.DepthStencil, GpuImage.Layout.DepthStencilAttachmentOptimal);
    }

    /**
     * Creates a render target.
     *
     * @param view view to render to
     * @param aspects aspects rendered
     * @param layout layout the image is rendered in
     */
    public RenderTarget(ImageView view, Flag<GpuImage.Aspect> aspects, GpuImage.Layout layout) {
        this.aspects = aspects;
        this.layout = layout;
        setView(view);
    }

    /**
     * Transitions the image to the layout it is rendered in.
     *
     * @param cmd command buffer to record to
     */
    public void transitionLayout(CommandBuffer cmd) {
        view.getImage().transitionLayout(cmd, layout);
    }

    /**
     * Sets the view.
     *
     * @param view view
     */
    public void setView(ImageView view) {
        this.view = view;
    }

    /**
     * Returns the view.
     *
     * @return view
     */
    public ImageView getView() {
        return view;
    }

    /**
     * Returns the format of the image.
     *
     * @return format
     */
    public Format getFormat() {
        return view.getImage().getFormat();
    }

    /**
     * Sets the layout.
     *
     * @param layout layout
     */
    public void setLayout(GpuImage.Layout layout) {
        this.layout = layout;
    }

    /**
     * Sets the clear depth.
     *
     * @param clearDepth clear depth
     */
    public void setClearDepth(float clearDepth) {
        this.clearDepth = clearDepth;
    }

    /**
     * Sets the clear stencil.
     *
     * @param clearStencil clear stencil
     */
    public void setClearStencil(int clearStencil) {
        this.clearStencil = clearStencil;
    }

    /**
     * Returns the image of the view.
     *
     * @return image
     */
    public GpuImage getImage() {
        return view.getImage();
    }

    /**
     * Returns the roles of the image.
     *
     * @return roles
     */
    public Flag<GpuImage.Role> getRoles() {
        return view.getImage().getRoles();
    }

    /**
     * Returns the aspects.
     *
     * @return aspects
     */
    public Flag<GpuImage.Aspect> getAspects() {
        return aspects;
    }

    /**
     * Returns the layout.
     *
     * @return layout
     */
    public GpuImage.Layout getLayout() {
        return layout;
    }

    /**
     * Returns the color blend.
     *
     * @return color blend
     */
    public ColorBlendAttachment getColorBlend() {
        return colorBlend;
    }

    /**
     * Returns the clear color.
     *
     * @return clear color
     */
    public ColorRGBA getClearColor() {
        return clearColor;
    }

    /**
     * Returns the clear depth.
     *
     * @return clear depth
     */
    public float getClearDepth() {
        return clearDepth;
    }

    /**
     * Returns the clear stencil.
     *
     * @return clear stencil
     */
    public int getClearStencil() {
        return clearStencil;
    }

    /**
     * Returns the width of the image.
     *
     * @return width in texels
     */
    public int getWidth() {
        return view.getImage().getSize().x;
    }

    /**
     * Returns the height of the image.
     *
     * @return height in texels
     */
    public int getHeight() {
        return view.getImage().getSize().y;
    }

}
