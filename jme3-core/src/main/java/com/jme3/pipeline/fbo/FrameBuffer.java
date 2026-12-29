package com.jme3.pipeline.fbo;

import com.jme3.commands.CommandBuffer;
import com.jme3.image.GpuImage;

import java.awt.*;

/**
 * Set of color and depth/stencil {@link RenderTarget render targets} rendered to together.
 */
public class FrameBuffer {

    private final RenderTarget[] colorTargets;
    private RenderTarget depthStencilTarget;

    /**
     * Creates a frame buffer.
     *
     * @param numColorTargets number of color targets
     */
    public FrameBuffer(int numColorTargets) {
        colorTargets = new RenderTarget[numColorTargets];
    }

    /**
     * Begins rendering to this frame buffer, transitioning every target to its layout first.
     *
     * @param cmd command buffer to record to
     * @param loadStore how the targets are loaded and stored
     */
    public void begin(CommandBuffer cmd, LoadStorePolicy loadStore) {
        // the command buffer transitions the targets
        cmd.cmdBeginFrameBufferDynamic(this, loadStore);
    }

    /**
     * Ends rendering to this frame buffer.
     *
     * @param cmd command buffer to record to
     */
    public void end(CommandBuffer cmd) {
        cmd.cmdEndFrameBuffer();
    }

    /**
     * Sets the color target of the slot. Its view may be null, to be {@link RenderTarget#setView set} before
     * rendering, for example to the image acquired from a presenter each frame.
     *
     * @param i color target slot
     * @param colorTarget color target to add
     */
    public void setColorTarget(int i, RenderTarget colorTarget) {
        assert colorTarget.getView() == null || colorTarget.getRoles().contains(GpuImage.Role.ColorAttachment)
                : "Color target must be a color attachment.";
        assert colorTarget.getAspects().contains(GpuImage.Aspect.Color)
                : "Color target must have a color aspect.";
        this.colorTargets[i] = colorTarget;
    }

    /**
     * Sets the depth/stencil target.
     *
     * @param depthStencilTarget target, or null for none
     */
    public void setDepthStencilTarget(RenderTarget depthStencilTarget) {
        assert depthStencilTarget == null || depthStencilTarget.getRoles().contains(GpuImage.Role.DepthStencilAttachment)
                : "Depth target must be a depth-stencil attachment.";
        assert depthStencilTarget == null || depthStencilTarget.getAspects().contains(GpuImage.Aspect.Depth)
                : "Depth target must have a depth aspect.";
        this.depthStencilTarget = depthStencilTarget;
    }

    /**
     * Returns the color targets.
     *
     * @return color targets
     */
    public RenderTarget[] getColorTargets() {
        return colorTargets;
    }

    /**
     * Returns a color target.
     *
     * @param i target index
     * @return target, or null if unset
     */
    public RenderTarget getColorTarget(int i) {
        return colorTargets[i];
    }

    /**
     * Returns the depth stencil target.
     *
     * @return depth stencil target
     */
    public RenderTarget getDepthStencilTarget() {
        return depthStencilTarget;
    }

    /**
     * Returns the number of color targets.
     *
     * @return color target count
     */
    public int getNumColorTargets() {
        return colorTargets.length;
    }

    /**
     * Tests whether there is a depth target.
     *
     * @return true if depth is used
     */
    public boolean isUsingDepth() {
        return depthStencilTarget != null;
    }

    /**
     * Tests whether the depth target has a stencil aspect.
     *
     * @return true if stencil is used
     */
    public boolean isUsingStencil() {
        return isUsingDepth() && depthStencilTarget.getAspects().containsAny(GpuImage.Aspect.Stencil);
    }

    /**
     * Returns the area covered by the targets: the largest width and height among them.
     *
     * @return area
     */
    public Point getArea() {
        Point p = new Point(0, 0);
        for (RenderTarget t : colorTargets) {
            p.x = Math.max(p.x, t.getWidth());
            p.y = Math.max(p.y, t.getHeight());
        }
        if (depthStencilTarget != null) {
            p.x = Math.max(p.x, depthStencilTarget.getWidth());
            p.y = Math.max(p.y, depthStencilTarget.getHeight());
        }
        return p;
    }

}
