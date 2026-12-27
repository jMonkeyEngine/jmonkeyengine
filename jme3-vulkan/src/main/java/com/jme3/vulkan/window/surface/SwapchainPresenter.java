package com.jme3.vulkan.window.surface;

import com.jme3.backend.PresentTarget;
import com.jme3.backend.Presenter;
import com.jme3.vulkan.window.surface.PresentColorSpace;
import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.vulkan.devices.GraphicalDevice;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.devices.PresentDevice;
import com.jme3.formats.Format;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.vulkan.window.VulkanWindow;
import com.jme3.window.WindowListener;

import java.util.Optional;

/**
 * A {@link Presenter} that presents to the surface of a {@link VulkanWindow}
 * through a {@link Swapchain}. It supplies only the swapchain images:
 * frames render to them through frame buffers of their own.
 *
 * <p>The presenter registers itself as a listener of the window. It builds
 * the swapchain when the window is created, rebuilds it when the window is
 * resized, and destroys it when the window is
 * destroyed, after waiting for the device to be idle. The device itself is
 * not owned by the presenter and survives window restarts. The swapchain is a
 * dependent of the device, so destroying the device destroys it too; the
 * presenter is then unavailable for good, and ignores window events.</p>
 *
 * <p>Override {@link #configureSwapchain(Swapchain.Builder)} to change the
 * format, present mode or image count.</p>
 */
public class SwapchainPresenter implements Presenter, WindowListener {

    private final LogicalDevice<?> device;
    private final CommandQueue graphicsQueue;
    private final CommandQueue presentQueue;
    private final VulkanWindow window;
    private final int preferredImageCount;

    private Swapchain swapchain;

    /**
     * Creates a presenter for the window. If the window is already created,
     * the swapchain is built immediately; otherwise it is built when the
     * window is created.
     *
     * @param device the device the swapchain is created on
     * @param window the window to present to
     * @param preferredImageCount the number of swapchain images to request,
     *                            typically the number of frames in flight
     * @param <D> the physical device type, which must provide graphics and present queues
     */
    public <D extends GraphicalDevice & PresentDevice> SwapchainPresenter(
            LogicalDevice<D> device, VulkanWindow window, int preferredImageCount) {
        this.device = device;
        this.graphicsQueue = device.getPhysicalDevice().getGraphics();
        this.presentQueue = device.getPhysicalDevice().getPresent();
        this.window = window;
        this.preferredImageCount = preferredImageCount;
        window.addListener(this);
        if (window.getSurface() != null) {
            createSwapchain();
        }
    }

    @Override
    public boolean isAvailable() {
        return swapchain != null && !isDeviceDestroyed();
    }

    /**
     * @return true once the device's destruction has begun, which also destroys the swapchain
     */
    private boolean isDeviceDestroyed() {
        return device.getLifecycle().isDestroying();
    }

    @Override
    public Optional<PresentTarget> acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis) {
        if (!isAvailable()) {
            return Optional.empty();
        }
        // null while the swapchain is being rebuilt
        return Optional.ofNullable(swapchain.acquireNextImage(signal, fence, timeoutMillis));
    }

    @Override
    public void present(PresentTarget target, Semaphore... waits) {
        if (!isAvailable()) {
            throw new IllegalStateException("Presenter is not available.");
        }
        if (!(target instanceof Swapchain.PresentImage)) {
            throw new IllegalArgumentException("Target was not acquired from this presenter.");
        }
        // also rejects images of a swapchain this presenter has since replaced
        swapchain.present(presentQueue, (Swapchain.PresentImage)target, waits);
    }

    /**
     * Configures the swapchain. Called whenever the swapchain is built or
     * rebuilt. By default, selects an sRGB BGRA format, mailbox presentation,
     * the window's framebuffer size and the preferred image count.
     *
     * @param s the swapchain builder
     */
    protected void configureSwapchain(Swapchain.Builder s) {
        s.selectFormat(Swapchain.format(Format.BGRA8_SRGB, PresentColorSpace.SrgbNonlinear));
        s.selectMode(Swapchain.PresentMode.Mailbox);
        s.selectExtentByWindow();
        s.selectImageCount(preferredImageCount);
    }

    @Override
    public void windowCreated() {
        if (!isDeviceDestroyed()) {
            createSwapchain();
        }
    }

    @Override
    public void windowDestroying() {
        destroySwapchain();
    }

    @Override
    public void reshape(int width, int height) {
        if (isAvailable()) {
            // rebuilt on the next acquire
            swapchain.setUpdateNeeded();
        }
    }

    @Override
    public void rescale(float xScale, float yScale) {}

    @Override
    public void gainFocus() {}

    @Override
    public void loseFocus() {}

    @Override
    public void handleWindowError(Throwable t) {}

    private void createSwapchain() {
        swapchain = Swapchain.build(device, window.getSurface(), s -> {
            s.addSupportedQueueFamily(graphicsQueue);
            s.addSupportedQueueFamily(presentQueue);
            configureSwapchain(s);
        });
        swapchain.setUpdater(Swapchain::update);
    }

    private void destroySwapchain() {
        if (swapchain == null) {
            return;
        }
        // once the device is being destroyed, it has destroyed the swapchain itself, and its
        // handle may already be freed, so it must not be waited on
        if (!isDeviceDestroyed()) {
            device.waitIdle();
            swapchain.destroy();
        }
        swapchain = null;
    }

}
