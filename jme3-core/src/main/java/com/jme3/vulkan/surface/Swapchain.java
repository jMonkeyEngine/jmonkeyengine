package com.jme3.vulkan.surface;

import com.jme3.math.IntVector;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.util.AbstractNativeBuilder;
import com.jme3.util.natives.AbstractNative;
import com.jme3.util.natives.DisposableManager;
import com.jme3.vulkan.*;
import com.jme3.vulkan.buffer.SharingMode;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandQueue;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.memory.MemoryProp;
import com.jme3.vulkan.pipeline.framebuffer.GeneralFrameBuffer;
import com.jme3.vulkan.pass.RenderPass;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.util.Extent2;
import com.jme3.vulkan.util.Flag;
import com.jme3.vulkan.util.IntEnum;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static com.jme3.renderer.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.*;

public class Swapchain extends AbstractNative<Long> {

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
    private final List<PresentImage> images = new ArrayList<>();
    private final Consumer<Builder> config;
    private final RenderTarget<ImageView<PresentImage>> outputTarget = RenderTarget.createColorTarget(null);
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
        this.object = VK_NULL_HANDLE;
        ref = DisposableManager.reference(this);
        device.getReference().addDependent(ref);
        surface.getReference().addDependent(ref);
    }

    @Override
    public Runnable createDestroyer() {
        return () -> KHRSwapchain.vkDestroySwapchainKHR(device.getNativeObject(), object, null);
    }

    public RenderTarget<ImageView<PresentImage>> acquireNextImage(MemoryStack stack, Semaphore signal, Fence fence, long timeoutMillis) {
        IntBuffer imageIndex = stack.mallocInt(1);
        int code = KHRSwapchain.vkAcquireNextImageKHR(device.getNativeObject(), object,
                TimeUnit.MILLISECONDS.toNanos(timeoutMillis), signal != null ? signal.getSemaphoreObject() : VK_NULL_HANDLE,
                fence != null ? fence.getNativeObject() : VK_NULL_HANDLE, imageIndex);
        if (updateNeeded || code == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR || code == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
            updateNeeded = false;
            if (updater == null) {
                throw new IllegalStateException("Swapchain is out of date.");
            }
            updater.accept(this);
            return null;
        }
        if (code != VK_SUCCESS) {
            throw new RuntimeException("Failed to acquire next swapchain image (exit code " + code + ")");
        }
        outputTarget.setImage(images.get(imageIndex.get(0)).getColorView());
        return outputTarget;
    }

    public RenderTarget<ImageView<PresentImage>> acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            return acquireNextImage(stack, signal, fence, timeoutMillis);
        }
    }

    public void present(CommandQueue presentQueue, PresentImage image, Semaphore... waits) {
        int imageIndex = images.indexOf(image);
        if (imageIndex < 0) {
            throw new IllegalArgumentException("Image does not belong to this swapchain.");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPresentInfoKHR info = VkPresentInfoKHR.calloc(stack)
                    .sType(KHRSwapchain.VK_STRUCTURE_TYPE_PRESENT_INFO_KHR)
                    .swapchainCount(1)
                    .pSwapchains(stack.longs(object))
                    .pImageIndices(stack.ints(imageIndex));
            if (waits.length > 0) {
                LongBuffer waitBuf = stack.mallocLong(waits.length);
                for (Semaphore w : waits) {
                    waitBuf.put(w.getSemaphoreObject());
                }
                info.pWaitSemaphores(waitBuf.flip());
            }
            check(KHRSwapchain.vkQueuePresentKHR(presentQueue.getQueue(), info));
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

    public RenderTarget<ImageView<PresentImage>> getOutputTarget() {
        return outputTarget;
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
     */
    public class PresentImage implements EngineImage {

        private final LogicalDevice<?> device;
        private final long id;
        private final IntVector size;
        private final ResourceLifecycle lifecycle;
        private final ImageView<PresentImage> colorView;
        private EngineImage.Layout layout = EngineImage.Layout.Undefined;
        private GeneralFrameBuffer frameBuffer;

        private PresentImage(LogicalDevice<?> device, long id) {
            this.device = device;
            this.id = id;
            this.size = new IntVector(extent.x, extent.y, 1);
            lifecycle = new ResourceLifecycle(this, () -> {});
            device.getLifecycle().addDependent(lifecycle);
            colorView = new ImageView<>(this, imageLayers > 1
                    ? ImageView.Type.TwoDimensionalArray : ImageView.Type.TwoDimensional);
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

        @Override
        public void transitionLayout(CommandBuffer cmd, EngineImage.Layout layout) {
            cmd.cmdTransitionLayout(this, this.layout, layout);
            this.layout = layout;
        }

        public ImageView<PresentImage> getColorView() {
            return colorView;
        }

        public void createFrameBuffer(RenderPass compat) {
            frameBuffer = new GeneralFrameBuffer(compat, extent.x, extent.y);
            frameBuffer.addColorTarget(frameBuffer.createColorTarget(colorView));
        }

        public GeneralFrameBuffer getFrameBuffer() {
            return frameBuffer;
        }

    }

    public class Builder extends AbstractNativeBuilder<Swapchain> {

        private final VkSurfaceCapabilitiesKHR caps;
        private final VkSurfaceFormatKHR.Buffer formats;
        private final IntBuffer modes;
        private final Collection<CommandQueue> queues = new ArrayList<>();

        private VkSurfaceFormatKHR selectedFormat;
        private VkExtent2D selectedExtent;
        private IntEnum<PresentMode> selectedMode;
        private Integer selectedImageCount;

        private Swapchain base;

        public Builder() {
            caps = VkSurfaceCapabilitiesKHR.malloc(stack);
            KHRSurface.vkGetPhysicalDeviceSurfaceCapabilitiesKHR(device.getPhysicalDevice().getHandle(), surface.getNativeObject(), caps);
            formats = enumerateBuffer(stack, n -> VkSurfaceFormatKHR.malloc(n, stack), (count, buffer)
                    -> KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(device.getPhysicalDevice().getHandle(),
                            surface.getNativeObject(), count, buffer));
            modes = enumerateBuffer(stack, stack::mallocInt, (count, buffer) ->
                    KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(device.getPhysicalDevice().getHandle(),
                            surface.getNativeObject(), count, buffer));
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
            if (object != VK_NULL_HANDLE) {
                createDestroyer().run();
                object = VK_NULL_HANDLE;
            }
            VkSurfaceCapabilitiesKHR caps = VkSurfaceCapabilitiesKHR.calloc(stack);
            KHRSurface.vkGetPhysicalDeviceSurfaceCapabilitiesKHR(
                    device.getPhysicalDevice().getHandle(), surface.getNativeObject(), caps);
            format = Format.byEnum(VulkanEnums.instance, selectedFormat.format());
            extent = new Extent2(selectedExtent);
            VkSwapchainCreateInfoKHR create = VkSwapchainCreateInfoKHR.calloc(stack)
                    .sType(KHRSwapchain.VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR)
                    .surface(surface.getNativeObject())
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
            if (base != null) {
                create.oldSwapchain(base.getNativeObject());
            } else {
                create.oldSwapchain(VK_NULL_HANDLE);
            }
            if (queues.size() > 1) {
                IntBuffer concurrent = stack.mallocInt(queues.size());
                for (CommandQueue q : queues) {
                    concurrent.put(q.getFamilyIndex());
                }
                concurrent.flip();
                create.imageSharingMode(SharingMode.Concurrent.getEnum())
                        .queueFamilyIndexCount(queues.size())
                        .pQueueFamilyIndices(concurrent);
            } else {
                create.imageSharingMode(SharingMode.Exclusive.getEnum());
            }
            LongBuffer ptr = stack.mallocLong(1);
            check(KHRSwapchain.vkCreateSwapchainKHR(device.getNativeObject(), create, null, ptr),
                    "Failed to create swapchain.");
            object = ptr.get(0);
            System.out.println("swapchain handle: " + object);
            LongBuffer imgs = enumerateBuffer(stack, stack::mallocLong, (c, b) ->
                    check(KHRSwapchain.vkGetSwapchainImagesKHR(device.getNativeObject(), object, c, b),
                            "Failed to get swapchain images."));
            Objects.requireNonNull(imgs, "Swapchain contains no images.");
            for (PresentImage i : images) {
                i.destroy();
            }
            images.clear();
            for (int i = 0; i < imgs.limit(); i++) {
                images.add(new PresentImage(device, imgs.get(i)));
            }
            ref.refresh();
            return Swapchain.this;
        }

        public void setBaseSwapchain(Swapchain base) {
            this.base = base;
        }

        public void addSupportedQueue(CommandQueue queue) {
            queues.add(queue);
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
            GLFW.glfwGetFramebufferSize(surface.getWindowHandle(), width, height);
            selectedExtent = VkExtent2D.malloc(stack);
            selectedExtent.width(Math.min(Math.max(width.get(0), caps.minImageExtent().width()), caps.maxImageExtent().width()));
            selectedExtent.height(Math.min(Math.max(width.get(0), caps.minImageExtent().height()), caps.maxImageExtent().height()));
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
