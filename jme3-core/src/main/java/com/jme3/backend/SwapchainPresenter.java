package com.jme3.backend;

import com.jme3.vulkan.ColorSpace;
import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.vulkan.devices.GraphicalDevice;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.devices.PresentDevice;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.surface.Swapchain;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.window.VulkanWindow;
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
 * not owned by the presenter and survives window restarts.</p>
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
    private boolean destroyed = false;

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
        return swapchain != null;
    }

    @Override
    public Optional<ImageView> acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis) {
        if (swapchain == null) {
            return Optional.empty();
        }
        // null while the swapchain is being rebuilt
        return Optional.ofNullable(swapchain.acquireNextImage(signal, fence, timeoutMillis));
    }

    @Override
    public void present(EngineImage image, Semaphore... waits) {
        if (swapchain == null) {
            throw new IllegalStateException("Presenter is not available.");
        }
        if (!(image instanceof Swapchain.PresentImage)) {
            throw new IllegalArgumentException("Image was not acquired from this presenter.");
        }
        // also rejects images of a swapchain this presenter has since replaced
        swapchain.present(presentQueue, (Swapchain.PresentImage)image, waits);
    }

    /**
     * Destroys the swapchain. The presenter ignores window events
     * afterwards. Must be called before the device is destroyed.
     */
    @Override
    public void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        destroySwapchain();
    }

    /**
     * Configures the swapchain. Called whenever the swapchain is built or
     * rebuilt. By default, selects an sRGB BGRA format, mailbox presentation,
     * the window's framebuffer size and the preferred image count.
     *
     * @param s the swapchain builder
     */
    protected void configureSwapchain(Swapchain.Builder s) {
        s.selectFormat(Swapchain.format(Format.BGRA8_SRGB, ColorSpace.SrgbNonlinear));
        s.selectMode(Swapchain.PresentMode.Mailbox);
        s.selectExtentByWindow();
        s.selectImageCount(preferredImageCount);
    }

    @Override
    public void windowCreated() {
        if (!destroyed) {
            createSwapchain();
        }
    }

    @Override
    public void windowDestroying() {
        destroySwapchain();
    }

    @Override
    public void reshape(int width, int height) {
        if (swapchain != null) {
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
        device.waitIdle();
        swapchain.destroy();
        swapchain = null;
    }

}
