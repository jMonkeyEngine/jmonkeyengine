package com.jme3.vulkan.pipeline.framebuffer;

import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.surface.Swapchain;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;

/**
 * Frame buffer that renders to a {@link Swapchain}. Its first color target is the present target,
 * which views the most recently {@link #acquireNextTarget(Semaphore, Fence, long) acquired}
 * swapchain image. Other color targets and the depth/stencil target are shared by every swapchain
 * image.
 */
public class OutputFrameBuffer extends FrameBuffer<ImageView<?>> {

    private final Swapchain swapchain;
    private final RenderTarget<ImageView<?>> presentTarget;

    public OutputFrameBuffer(Swapchain swapchain) {
        this.swapchain = swapchain;
        this.presentTarget = RenderTarget.createColorTarget(swapchain.getImages().get(0).getColorView());
        getColorTargets().add(presentTarget);
    }

    /**
     * Acquires the next swapchain image and points the present target at it.
     *
     * @param signal semaphore signaled when the image is ready to be rendered to (may be null)
     * @param fence fence signaled when the image is ready to be rendered to (may be null)
     * @param timeoutMillis maximum time to wait for an image
     */
    public Swapchain.PresentImage acquireNextTarget(Semaphore signal, Fence fence, long timeoutMillis) {
        RenderTarget<ImageView<Swapchain.PresentImage>> acquired = swapchain.acquireNextImage(signal, fence, timeoutMillis);
        if (acquired == null) {
            return null;
        }
        presentTarget.setImage(acquired.getView());
        return acquired.getView().getImage();
    }

    public RenderTarget<ImageView<?>> getPresentTarget() {
        return presentTarget;
    }

    public Swapchain getSwapchain() {
        return swapchain;
    }

}
