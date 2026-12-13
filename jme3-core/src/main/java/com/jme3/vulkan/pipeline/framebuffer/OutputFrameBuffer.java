package com.jme3.vulkan.pipeline.framebuffer;

import com.jme3.vulkan.surface.Swapchain;

@Deprecated
public class OutputFrameBuffer extends FrameBuffer {

    private final Swapchain swapchain;
    private final RenderTarget presentTarget;

    public OutputFrameBuffer(Swapchain swapchain) {
        this.swapchain = swapchain;
        this.presentTarget = RenderTarget.createColorTarget(swapchain.getImages().get(0).getColorView());
        getColorTargets().add(presentTarget);
    }

    public RenderTarget getPresentTarget() {
        return presentTarget;
    }

    public Swapchain getSwapchain() {
        return swapchain;
    }

}
