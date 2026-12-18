package com.jme3.vulkan.surface;

import com.jme3.backend.PresentTarget;
import com.jme3.math.IntVector;
import com.jme3.util.AbstractNativeBuilder;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.ColorSpace;
import com.jme3.vulkan.MemoryProp;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.buffer.SharingMode;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.VulkanImageView;
import com.jme3.vulkan.images.newimage.QueueOwnership;
import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.sync.BinarySemaphore;
import com.jme3.vulkan.sync.VulkanBinarySemaphore;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.util.Extent2;
import com.jme3.vulkan.util.Flag;
import com.jme3.vulkan.util.IntEnum;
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

    public static final String EXTENSION_NAME = KHRSwapchain.VK_KHR_SWAPCHAIN_EXTENSION_NAME;

    public enum PresentMode implements IntEnum<PresentMode> {

        FirstInFirstOut(KHRSurface.VK_PRESENT_MODE_FIFO_KHR),
        FirstInFirstOutRelaxed(KHRSurface.VK_PRESENT_MODE_FIFO_RELAXED_KHR),
        Immediate(KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR),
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
    private Flag<EngineImage.Role> imageUsage = EngineImage.Role.ColorAttachment;
    private Consumer<Swapchain> updater;
    private boolean updateNeeded = false;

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

    public void update() {
        update(null);
    }

    public void update(Consumer<Builder> update) {
        Builder b = new Builder();
        config.accept(b);
        if (update != null) {
            update.accept(b);
        }
        b.build();
    }

    public void setUpdateNeeded() {
        updateNeeded = true;
    }

    public void setUpdater(Consumer<Swapchain> updater) {
        this.updater = updater;
    }

    public LogicalDevice getDevice() {
        return device;
    }

    public Surface getSurface() {
        return surface;
    }

    public List<PresentImage> getImages() {
        return Collections.unmodifiableList(images);
    }

    public Extent2 getExtent() {
        return extent;
    }

    public Format getFormat() {
        return format;
    }

    public int getImageLayers() {
        return imageLayers;
    }

    public Flag<EngineImage.Role> getImageUsage() {
        return imageUsage;
    }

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
    public class PresentImage implements EngineImage, PresentTarget {

        private final LogicalDevice<?> device;
        private final long id;
        private final IntVector size;
        private final ResourceLifecycle lifecycle;
        private final ImageView colorView;
        private final BinarySemaphore renderComplete;
        private EngineImage.Layout layout = EngineImage.Layout.Undefined;
        private final QueueOwnership ownership;

        /**
         * @param concurrent true if the swapchain shares its images concurrently between the
         *                   queue families using it, which is when there is more than one
         */
        private PresentImage(LogicalDevice<?> device, long id, boolean concurrent) {
            this.device = device;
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
        public LogicalDevice<?> getDevice() {
            return device;
        }

        @Override
        public long getHandle() {
            return id;
        }

        @Override
        public EngineImage.Type getType() {
            return EngineImage.Type.TwoDimensional;
        }

        @Override
        public Format getFormat() {
            return format;
        }

        @Override
        public EngineImage.Layout getLayout() {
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
        public EngineImage.Tiling getTiling() {
            return EngineImage.Tiling.Optimal;
        }

        @Override
        public Flag<EngineImage.Role> getRoles() {
            return imageUsage;
        }

        @Override
        public Flag<EngineImage.Create> getCreateFlags() {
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
        public void transitionLayout(CommandBuffer cmd, EngineImage.Layout layout) {
            ownership.acquire(cmd, this, this.layout);
            if (this.layout == EngineImage.Layout.Undefined) {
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
                    .imageUsage(imageUsage.bits())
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

        public void setBaseSwapchain(Swapchain base) {
            this.base = base;
        }

        public void addSupportedQueueFamily(CommandQueue queue) {
            queues.add(queue.getFamilyIndex());
        }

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

        public int selectImageCount(int preferredCount) {
            if (preferredCount < caps.minImageCount()) {
                preferredCount = caps.minImageCount();
            } else if (caps.maxImageCount() > 0 && preferredCount > caps.maxImageCount()) {
                preferredCount = caps.maxImageCount();
            }
            return (selectedImageCount = preferredCount);
        }

        public void setImageLayers(int layers) {
            Swapchain.this.imageLayers = layers;
        }

        public void setImageUsage(Flag<EngineImage.Role> usage) {
            Swapchain.this.imageUsage = usage;
        }

        public int getMinImageCount() {
            return caps.minImageCount();
        }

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

    public static FormatColorSpace format(Format format, IntEnum<ColorSpace> colorSpace) {
        return new FormatColorSpace(format, colorSpace);
    }

    public static class FormatColorSpace {

        public final Format format;
        public final IntEnum<ColorSpace> colorSpace;

        public FormatColorSpace(Format format, IntEnum<ColorSpace> colorSpace) {
            this.format = format;
            this.colorSpace = colorSpace;
        }

    }

}
