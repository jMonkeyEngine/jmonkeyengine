package com.jme3.vulkan.pipeline.framebuffer;

import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.images.newimage.EngineImage;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class FrameBuffer {

    private final List<RenderTarget> colorTargets = new ArrayList<>();
    private RenderTarget depthStencilTarget;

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

    public void end(CommandBuffer cmd) {
        cmd.cmdEndFrameBuffer();
    }

    /**
     * Adds a color target. Its view may be null, to be {@link RenderTarget#setView set} before
     * rendering, for example to the image acquired from a presenter each frame.
     *
     * @param colorTarget color target to add
     * @return index of the target
     */
    public int addColorTarget(RenderTarget colorTarget) {
        assert colorTarget.getView() == null || colorTarget.getRoles().contains(EngineImage.Role.ColorAttachment)
                : "Color target must be a color attachment.";
        assert colorTarget.getAspects().contains(EngineImage.Aspect.Color)
                : "Color target must have a color aspect.";
        colorTargets.add(colorTarget);
        return colorTargets.size() - 1;
    }

    public void setDepthStencilTarget(RenderTarget depthStencilTarget) {
        assert depthStencilTarget == null || depthStencilTarget.getRoles().contains(EngineImage.Role.DepthStencilAttachment)
                : "Depth target must be a depth-stencil attachment.";
        assert depthStencilTarget == null || depthStencilTarget.getAspects().contains(EngineImage.Aspect.Depth)
                : "Depth target must have a depth aspect.";
        this.depthStencilTarget = depthStencilTarget;
    }

    public List<RenderTarget> getColorTargets() {
        return colorTargets;
    }

    public RenderTarget getDepthStencilTarget() {
        return depthStencilTarget;
    }

    public boolean isUsingDepth() {
        return depthStencilTarget != null;
    }

    public boolean isUsingStencil() {
        return isUsingDepth() && depthStencilTarget.getAspects().containsAny(EngineImage.Aspect.Stencil);
    }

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
