package com.jme3.vulkan.window.surface;

/**
 * Decides when a swapchain is out of date, and rebuilds it.
 */
public interface SwapchainUpdater {

    /**
     * Tests whether a swapchain needs rebuilding after acquiring an image.
     *
     * @param swapchain swapchain
     * @param imageAcquireCode result code of the image acquisition
     * @return true if out of date
     */
    boolean outOfDate(Swapchain swapchain, int imageAcquireCode);

    /**
     * Rebuilds a swapchain.
     *
     * @param swapchain swapchain to rebuild
     */
    void update(Swapchain swapchain);

}
