package com.jme3.vulkan.window.surface;

import com.jme3.backend.PresentTarget;
import com.jme3.commands.CommandBuffer;
import com.jme3.formats.Format;
import com.jme3.image.ColorSwizzle;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;
import com.jme3.image.QueueOwnership;
import com.jme3.math.IntVector;
import com.jme3.memory.MemoryProp;
import com.jme3.pipeline.PipelineStage;
import com.jme3.sync.BinarySemaphore;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.util.AbstractNativeBuilder;
import com.jme3.util.Flag;
import com.jme3.util.IntEnum;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.buffer.SharingMode;
import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.image.VulkanImageView;
import com.jme3.vulkan.sync.VulkanBinarySemaphore;
import com.jme3.vulkan.util.Extent2;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.VK_NULL_HANDLE;
import static org.lwjgl.vulkan.VK10.VK_SUCCESS;

/**
 * Vulkan swapchain presenting to a {@link Surface}. The swapchain is created by its
 * {@link Builder} and recreated by {@link #update()}, which replaces its handle and images.
 * It lives until it, its device, or its surface is destroyed.
 */
public class Swapchain implements Destructable {

    /** Name of the device extension swapchains require. */
    public static final String EXTENSION_NAME = KHRSwapchain.VK_KHR_SWAPCHAIN_EXTENSION_NAME;

    /**
     * How presented images are queued for display.
     */
    public enum PresentMode implements IntEnum<PresentMode> {

        /**
         * Images are queued and shown on vertical blank; never tears. Always supported.
         */
        FirstInFirstOut(KHRSurface.VK_PRESENT_MODE_FIFO_KHR),
        /**
         * Like {@link #FirstInFirstOut}, but a late image is shown immediately, which may tear.
         */
        FirstInFirstOutRelaxed(KHRSurface.VK_PRESENT_MODE_FIFO_RELAXED_KHR),
        /**
         * Images are shown immediately, which may tear.
         */
        Immediate(KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR),
        /**
         * Shows the newest queued image on vertical blank, replacing older queued images; never
         * tears.
         */
        Mailbox(KHRSurface.VK_PRESENT_MODE_MAILBOX_KHR);

        private final int vkEnum;

        PresentMode(int vkEnum) {
            this.vkEnum = vkEnum;
        }

        @Override
        public int getEnum() {
            return vkEnum;
        }

    }

    private final LogicalDevice<?> device;
    private final Surface surface;
    private final Handle handle = new Handle();
    private final ResourceLifecycle lifecycle;
    private final List<PresentImage> images = new ArrayList<>();
    private final Consumer<Builder> config;
    private Extent2 extent;
    private Format format;
    private int imageLayers = 1;
    private Flag<GpuImage.Role> imageUsage = GpuImage.Role.ColorAttachment;
    private Consumer<Swapchain> updater;
    private boolean updateNeeded = false;

    /**
     * Creates a swapchain that is not built yet. Use {@link #build(LogicalDevice, Surface,
     * Consumer)} to create a built swapchain.
     *
     * @param device logical device
     * @param surface surface to present to
     * @param config configures the builder each time the swapchain is built
     */
    public Swapchain(LogicalDevice<?> device, Surface surface, Consumer<Builder> config) {
        this.device = device;
        this.surface = surface;
        this.config = config;
        // the destroyer must not reference this, or the leak backstop could never see it
        VkDevice deviceHandle = device.getHandle();
        Handle h = handle;
        lifecycle = new ResourceLifecycle(this, () -> h.destroy(deviceHandle));
        device.getLifecycle().addDependent(lifecycle);
        surface.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Returns the swapchain handle.
     *
     * @return current {@code VkSwapchainKHR} handle, or {@code VK_NULL_HANDLE} if the
     * swapchain has not been built
     */
    public long getHandle() {
        return handle.id;
    }

    /**
     * Acquires the next image to render to.
     *
     * If the swapchain needs to be rebuilt, it is rebuilt instead, and no image is acquired, so
     * {@code signal} and {@code fence} are not signaled. An image acquired from a swapchain that
     * no longer matches the surface exactly is still returned, and the swapchain is rebuilt on the
     * next acquisition, since the image's semaphore is signaled and must be waited on.
     *
     * @param stack memory stack for temporary allocations
     * @param signal semaphore to signal once the image is available, or null
     * @param fence fence to signal once the image is available, or null
     * @param timeoutMillis milliseconds to wait for an image
     * @return the acquired image, or null if the swapchain was rebuilt instead
     */
    public PresentImage acquireNextImage(MemoryStack stack, Semaphore signal, Fence fence, long timeoutMillis) {
        if (updateNeeded) {
            rebuild();
            return null;
        }
        IntBuffer imageIndex = stack.mallocInt(1);
        int code = KHRSwapchain.vkAcquireNextImageKHR(device.getHandle(), handle.id,
                TimeUnit.MILLISECONDS.toNanos(timeoutMillis), signal != null ? signal.getSemaphoreObject() : VK_NULL_HANDLE,
                fence != null ? fence.getId() : VK_NULL_HANDLE, imageIndex);
        if (code == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR) {
            // nothing was acquired, so nothing was signaled
            rebuild();
            return null;
        }
        if (code == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
            updateNeeded = true;
        } else if (code != VK_SUCCESS) {
            throw new RuntimeException("Failed to acquire next swapchain image (exit code " + code + ")");
        }
        return images.get(imageIndex.get(0));
    }

    private void rebuild() {
        updateNeeded = false;
        if (updater == null) {
            throw new IllegalStateException("Swapchain is out of date.");
        }
        updater.accept(this);
    }

    /**
     * Acquires the next image to render to; see {@link #acquireNextImage(MemoryStack, Semaphore,
     * Fence, long)}.
     *
     * @param signal semaphore to signal once the image is available, or null
     * @param fence fence to signal once the image is available, or null
     * @param timeoutMillis milliseconds to wait for an image
     * @return the acquired image, or null if the swapchain was rebuilt instead
     */
    public PresentImage acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            return acquireNextImage(stack, signal, fence, timeoutMillis);
        }
    }

    /**
     * Presents an image of this swapchain once its {@link PresentImage#getRenderCompleteSync()
     * render-complete semaphore} and any additional semaphores are signaled.
     *
     * @param presentQueue queue to present on
     * @param image image acquired from this swapchain
     * @param waits additional semaphores to wait on
     */
    public void present(CommandQueue presentQueue, PresentImage image, Semaphore... waits) {
        int imageIndex = images.indexOf(image);
        if (imageIndex < 0) {
            throw new IllegalArgumentException("Image does not belong to this swapchain.");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPresentInfoKHR info = VkPresentInfoKHR.calloc(stack)
                    .sType(KHRSwapchain.VK_STRUCTURE_TYPE_PRESENT_INFO_KHR)
                    .swapchainCount(1)
                    .pSwapchains(stack.longs(handle.id))
                    .pImageIndices(stack.ints(imageIndex));
            LongBuffer waitBuf = stack.mallocLong(waits.length + 1);
            waitBuf.put(image.getRenderCompleteSync().getSemaphoreObject());
            for (Semaphore w : waits) {
                waitBuf.put(w.getSemaphoreObject());
            }
            info.pWaitSemaphores(waitBuf.flip());
            int code;
            // the queue's monitor guards every use of it, see CommandQueue#submit
            synchronized (presentQueue) {
                code = KHRSwapchain.vkQueuePresentKHR(presentQueue.getQueue(), info);
            }
            if (code == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR || code == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
                // rebuilt on the next acquisition
                updateNeeded = true;
            } else {
                check(code);
            }
        }
    }

    /**
     * Rebuilds the swapchain with its configuration, replacing its handle and images.
     */
    public void update() {
        update(null);
    }

    /**
     * Rebuilds the swapchain with its configuration followed by {@code update}, replacing its
     * handle and images.
     *
     * @param update further configures the builder, or null
     */
    public void update(Consumer<Builder> update) {
        Builder b = new Builder();
        config.accept(b);
        if (update != null) {
            update.accept(b);
        }
        b.build();
    }

    /**
     * Marks the swapchain to be rebuilt on the next acquisition.
     */
    public void setUpdateNeeded() {
        updateNeeded = true;
    }

    /**
     * Sets what rebuilds the swapchain when it is out of date, usually by calling {@link
     * #update()}.
     *
     * @param updater called when the swapchain needs rebuilding
     */
    public void setUpdater(Consumer<Swapchain> updater) {
        this.updater = updater;
    }

    /**
     * Returns the device of the swapchain.
     *
     * @return logical device
     */
    public LogicalDevice getDevice() {
        return device;
    }

    /**
     * Returns the surface presented to.
     *
     * @return surface
     */
    public Surface getSurface() {
        return surface;
    }

    /**
     * Returns the images of the swapchain.
     *
     * @return unmodifiable list of images
     */
    public List<PresentImage> getImages() {
        return Collections.unmodifiableList(images);
    }

    /**
     * Returns the size of the images.
     *
     * @return image extent
     */
    public Extent2 getExtent() {
        return extent;
    }

    /**
     * Returns the format of the images.
     *
     * @return image format
     */
    public Format getFormat() {
        return format;
    }

    /**
     * Returns the array layers of each image.
     *
     * @return array layer count
     */
    public int getImageLayers() {
        return imageLayers;
    }

    /**
     * Returns the roles the images are created for.
     *
     * @return image roles
     */
    public Flag<GpuImage.Role> getImageUsage() {
        return imageUsage;
    }

    /**
     * Creates and builds a swapchain.
     *
     * @param device logical device
     * @param surface surface to present to
     * @param config configures the builder, now and each time the swapchain is rebuilt
     * @return the built swapchain
     */
    public static Swapchain build(LogicalDevice<?> device, Surface surface, Consumer<Builder> config) {
        Builder b = new Swapchain(device, surface, config).new Builder();
        config.accept(b);
        return b.build();
    }

    /**
     * Image owned by the swapchain. Its {@link #getLifecycle() lifecycle} only destroys what
     * was created from it, such as its color view, since the swapchain itself frees the image.
     * Present images are destroyed when the swapchain is rebuilt.
     *
     * <p>Each image has its own render-complete semaphore, which the frame rendering to the
     * image signals and presentation waits on. A binary semaphore waited on by a present can
     * only be reused once the presentation engine is done with it, which is known only when
     * the same image is acquired again; a semaphore per frame in flight would be signaled
     * again too early whenever frames and images do not cycle in step.</p>
     */
    public class PresentImage implements GpuImage, PresentTarget {
        private final long id;
        private final IntVector size;
        private final ResourceLifecycle lifecycle;
        private final ImageView colorView;
        private final BinarySemaphore renderComplete;
        private GpuImage.Layout layout = GpuImage.Layout.Undefined;
        private final QueueOwnership ownership;

        /**
         * @param concurrent true if the swapchain shares its images concurrently between the
         *                   queue families using it, which is when there is more than one
         */
        private PresentImage(LogicalDevice<?> device, long id, boolean concurrent) {
            this.id = id;
            this.ownership = new QueueOwnership(concurrent);
            this.size = new IntVector(extent.x, extent.y, 1);
            lifecycle = new ResourceLifecycle(this, () -> {});
            // destroyed before the swapchain, which frees the image
            Swapchain.this.lifecycle.addDependent(lifecycle);
            colorView = new VulkanImageView(device, this, imageLayers > 1
                    ? ImageView.Type.TwoDimensionalArray : ImageView.Type.TwoDimensional,
                    getFormat(), ColorSwizzle.NORMAL, getFormat().getAspects().getImageAspect(),
                    0, getMipLevels(), 0, getArrayLayers());
            renderComplete = new VulkanBinarySemaphore(device);
            lifecycle.addDependent(renderComplete.getLifecycle());
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            return lifecycle;
        }

        @Override
        public long getHandle() {
            return id;
        }

        @Override
        public GpuImage.Type getType() {
            return GpuImage.Type.TwoDimensional;
        }

        @Override
        public Format getFormat() {
            return format;
        }

        @Override
        public GpuImage.Layout getLayout() {
            return layout;
        }

        @Override
        public IntVector getSize() {
            return size;
        }

        @Override
        public int getSamples() {
            return 1;
        }

        @Override
        public int getMipLevels() {
            return 1; // swapchain images always have only 1 mipmap
        }

        @Override
        public int getArrayLayers() {
            return imageLayers;
        }

        @Override
        public GpuImage.Tiling getTiling() {
            return GpuImage.Tiling.Optimal;
        }

        @Override
        public Flag<GpuImage.Role> getRoles() {
            return imageUsage;
        }

        @Override
        public Flag<GpuImage.Create> getCreateFlags() {
            return Flag.empty();
        }

        /**
         * @return no properties, since swapchain image memory is not exposed
         */
        @Override
        public Flag<MemoryProp> getMemoryProperties() {
            return Flag.empty();
        }

        /**
         * Swapchain images have a single mip level and are presented as they are.
         *
         * @return false
         */
        @Override
        public boolean isMipmapGenerationSupported() {
            return false;
        }

        @Override
        public void transitionLayout(CommandBuffer cmd, GpuImage.Layout layout) {
            ownership.acquire(cmd, this, this.layout);
            if (this.layout == GpuImage.Layout.Undefined) {
                // the image may still be read by the presentation engine until the acquire semaphore,
                // which frames wait on at ColorAttachmentOutput, so the transition must chain with that wait
                cmd.cmdTransitionLayout(this, this.layout, layout,
                        PipelineStage.ColorAttachmentOutput, layout.getStageHint());
            } else {
                cmd.cmdTransitionLayout(this, this.layout, layout);
            }
            this.layout = layout;
        }

        @Override
        public int getQueueFamily() {
            return ownership.getFamily();
        }

        @Override
        public void releaseOwnership(CommandBuffer cmd, int dstFamily) {
            ownership.release(cmd, this, layout, dstFamily);
        }

        /**
         * Returns the color view of the image.
         *
         * @return color view
         */
        public ImageView getColorView() {
            return colorView;
        }

        @Override
        public ImageView getView() {
            return colorView;
        }

        /**
         * @return semaphore that rendering to this image must signal, and which presenting
         * the image waits on; destroyed along with the image
         */
        @Override
        public Semaphore getRenderCompleteSync() {
            return renderComplete;
        }

    }

    /**
     * Builds or rebuilds the swapchain. Selects the format, present mode, extent and image count
     * from what the surface supports; a format, present mode and image count must be selected
     * before building, and the extent defaults to the window's.
     */
    public class Builder extends AbstractNativeBuilder<Swapchain> {

        private final VkSurfaceCapabilitiesKHR caps;
        private final VkSurfaceFormatKHR.Buffer formats;
        private final IntBuffer modes;
        private final Set<Integer> queues = new HashSet<>();

        private VkSurfaceFormatKHR selectedFormat;
        private VkExtent2D selectedExtent;
        private IntEnum<PresentMode> selectedMode;
        private Integer selectedImageCount;

        private Swapchain base;

        /**
         * Creates a builder, querying what the surface supports.
         *
         * @throws UnsupportedOperationException if the device does not support swapchains for the
         *     surface
         */
        public Builder() {
            caps = VkSurfaceCapabilitiesKHR.malloc(stack);
            KHRSurface.vkGetPhysicalDeviceSurfaceCapabilitiesKHR(device.getPhysicalDevice().getHandle(), surface.getHandle(), caps);
            formats = enumerateBuffer(stack, n -> VkSurfaceFormatKHR.malloc(n, stack), (count, buffer)
                    -> KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(device.getPhysicalDevice().getHandle(),
                            surface.getHandle(), count, buffer));
            modes = enumerateBuffer(stack, stack::mallocInt, (count, buffer) ->
                    KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(device.getPhysicalDevice().getHandle(),
                            surface.getHandle(), count, buffer));
            if (formats == null || modes == null) {
                throw new UnsupportedOperationException("Swapchains are not supported by the device.");
            }
        }

        @Override
        protected Swapchain construct() {
            if (selectedFormat == null) {
                throw new IllegalStateException("Format not selected.");
            }
            if (selectedMode == null) {
                throw new IllegalStateException("Mode not selected.");
            }
            if (selectedExtent == null) {
                selectExtentByWindow();
            }
            if (selectedImageCount == null) {
                throw new IllegalStateException("Image count not selected.");
            }
            VkSurfaceCapabilitiesKHR caps = VkSurfaceCapabilitiesKHR.calloc(stack);
            KHRSurface.vkGetPhysicalDeviceSurfaceCapabilitiesKHR(
                    device.getPhysicalDevice().getHandle(), surface.getHandle(), caps);
            format = Format.byEnum(VulkanEnums.instance, selectedFormat.format());
            extent = new Extent2(selectedExtent);
            VkSwapchainCreateInfoKHR create = VkSwapchainCreateInfoKHR.calloc(stack)
                    .sType(KHRSwapchain.VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR)
                    .surface(surface.getHandle())
                    .minImageCount(selectedImageCount)
                    .imageFormat(selectedFormat.format())
                    .imageColorSpace(selectedFormat.colorSpace())
                    .imageExtent(selectedExtent)
                    .imageArrayLayers(imageLayers)
                    .imageUsage(VulkanEnums.instance.getImageRoleFlag(imageUsage))
                    .preTransform(caps.currentTransform())
                    .compositeAlpha(CompositeAlpha.Opaque.bits())
                    .presentMode(selectedMode.getEnum())
                    .clipped(true);
            // the swapchain being replaced, so presentation can move over to the new one
            long old = handle.id;
            create.oldSwapchain(base != null ? base.getHandle() : old);
            if (queues.size() > 1) {
                IntBuffer concurrent = stack.mallocInt(queues.size());
                for (int q : queues) {
                    concurrent.put(q);
                }
                create.imageSharingMode(SharingMode.Concurrent.getEnum())
                        .queueFamilyIndexCount(concurrent.flip().remaining())
                        .pQueueFamilyIndices(concurrent);
            } else {
                create.imageSharingMode(SharingMode.Exclusive.getEnum());
            }
            LongBuffer ptr = stack.mallocLong(1);
            check(KHRSwapchain.vkCreateSwapchainKHR(device.getHandle(), create, null, ptr),
                    "Failed to create swapchain.");
            long created = ptr.get(0);
            LongBuffer imgs = enumerateBuffer(stack, stack::mallocLong, (c, b) ->
                    check(KHRSwapchain.vkGetSwapchainImagesKHR(device.getHandle(), created, c, b),
                            "Failed to get swapchain images."));
            Objects.requireNonNull(imgs, "Swapchain contains no images.");
            if (!images.isEmpty()) {
                // frames still in flight may be rendering to or presenting the old images
                device.waitIdle();
            }
            // views of the old images must be destroyed before the old swapchain frees them
            for (PresentImage i : images) {
                i.destroy();
            }
            images.clear();
            if (old != VK_NULL_HANDLE) {
                KHRSwapchain.vkDestroySwapchainKHR(device.getHandle(), old, null);
            }
            handle.id = created;
            for (int i = 0; i < imgs.limit(); i++) {
                images.add(new PresentImage(device, imgs.get(i), queues.size() > 1));
            }
            return Swapchain.this;
        }

        /**
         * Sets the swapchain to be replaced, so presentation can move over to the new one.
         *
         * @param base swapchain being replaced, or null for the current one
         */
        public void setBaseSwapchain(Swapchain base) {
            this.base = base;
        }

        /**
         * Allows a queue's family to use the images, which become concurrently shared if more than
         * one family is added.
         *
         * @param queue queue that will use the images
         */
        public void addSupportedQueueFamily(CommandQueue queue) {
            queues.add(queue.getFamilyIndex());
        }

        /**
         * Selects a preferred format the surface supports, or the surface's first format if none
         * are supported.
         *
         * @param preferredFormats formats in order of preference
         * @return selected surface format
         */
        public VkSurfaceFormatKHR selectFormat(FormatColorSpace... preferredFormats) {
            for (VkSurfaceFormatKHR f : formats) {
                for (int i = 0; i < preferredFormats.length; i += 2) {
                    if (f.format() == preferredFormats[i].format.getEnum(VulkanEnums.instance)
                            && f.colorSpace() == preferredFormats[i].colorSpace.getEnum()) {
                        return (selectedFormat = f);
                    }
                }
            }
            return (selectedFormat = formats.get(0));
        }

        /**
         * Selects the first preferred present mode the surface supports, or {@link
         * PresentMode#FirstInFirstOut} if none are.
         *
         * @param preferredModes present modes in order of preference
         * @return selected present mode
         */
        @SafeVarargs
        public final IntEnum<PresentMode> selectMode(IntEnum<PresentMode>... preferredModes) {
            for (IntEnum<PresentMode> m : preferredModes) {
                for (int i = 0; i < modes.limit(); i++) {
                    if (modes.get(i) == m.getEnum()) {
                        return (selectedMode = m);
                    }
                }
            }
            return (selectedMode = PresentMode.FirstInFirstOut);
        }

        /**
         * Selects the surface's current extent, or the window's size in pixels clamped to what the
         * surface supports.
         *
         * @return selected extent
         */
        public VkExtent2D selectExtentByWindow() {
            if (caps.currentExtent().width() != UINT32_MAX) {
                return (selectedExtent = caps.currentExtent());
            }
            IntBuffer width = stack.mallocInt(1);
            IntBuffer height = stack.mallocInt(1);
            SDLVideo.SDL_GetWindowSizeInPixels(surface.getWindowHandle(), width, height);
            selectedExtent = VkExtent2D.malloc(stack);
            selectedExtent.width(Math.min(Math.max(width.get(0), caps.minImageExtent().width()), caps.maxImageExtent().width()));
            selectedExtent.height(Math.min(Math.max(height.get(0), caps.minImageExtent().height()), caps.maxImageExtent().height()));
            return selectedExtent;
        }

        /**
         * Selects an image count, clamped to what the surface supports.
         *
         * @param preferredCount preferred number of images
         * @return selected image count
         */
        public int selectImageCount(int preferredCount) {
            if (preferredCount < caps.minImageCount()) {
                preferredCount = caps.minImageCount();
            } else if (caps.maxImageCount() > 0 && preferredCount > caps.maxImageCount()) {
                preferredCount = caps.maxImageCount();
            }
            return (selectedImageCount = preferredCount);
        }

        /**
         * Sets the array layers of each image.
         *
         * @param layers array layer count
         */
        public void setImageLayers(int layers) {
            Swapchain.this.imageLayers = layers;
        }

        /**
         * Sets the roles the images are created for.
         *
         * @param usage image roles
         */
        public void setImageUsage(Flag<GpuImage.Role> usage) {
            Swapchain.this.imageUsage = usage;
        }

        /**
         * Returns the fewest images the surface supports.
         *
         * @return minimum image count
         */
        public int getMinImageCount() {
            return caps.minImageCount();
        }

        /**
         * Returns the most images the surface supports.
         *
         * @return maximum image count, or 0 for no limit
         */
        public int getMaxImageCount() {
            return caps.maxImageCount();
        }

    }

    /**
     * Holds the current swapchain handle, which changes whenever the swapchain is rebuilt, so
     * the lifecycle's destroyer can reach it without referencing the swapchain.
     */
    private static class Handle {

        private long id = VK_NULL_HANDLE;

        private void destroy(VkDevice device) {
            if (id != VK_NULL_HANDLE) {
                KHRSwapchain.vkDestroySwapchainKHR(device, id, null);
                id = VK_NULL_HANDLE;
            }
        }

    }

    /**
     * Pairs a format with a color space.
     *
     * @param format image format
     * @param colorSpace color space
     * @return format and color space pair
     */
    public static FormatColorSpace format(Format format, IntEnum<PresentColorSpace> colorSpace) {
        return new FormatColorSpace(format, colorSpace);
    }

    /**
     * A format paired with a color space, as a swapchain format preference.
     */
    public static class FormatColorSpace {

        /** Image format. */
        public final Format format;
        /** Color space. */
        public final IntEnum<PresentColorSpace> colorSpace;

        /**
         * Pairs a format with a color space.
         *
         * @param format image format
         * @param colorSpace color space
         */
        public FormatColorSpace(Format format, IntEnum<PresentColorSpace> colorSpace) {
            this.format = format;
            this.colorSpace = colorSpace;
        }

    }

}
