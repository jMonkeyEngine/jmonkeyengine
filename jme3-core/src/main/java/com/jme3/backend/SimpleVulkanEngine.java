package com.jme3.backend;

import com.jme3.app.Application;
import com.jme3.vulkan.ColorSpace;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.VulkanLogger;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.alloc.BufferType;
import com.jme3.vulkan.buffer.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.alloc.VmaMemoryAllocator;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.descriptors.DescriptorSet;
import com.jme3.vulkan.devices.DeviceFeature;
import com.jme3.vulkan.devices.DeviceFilter;
import com.jme3.vulkan.devices.GeneralPhysicalDevice;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.pipeline.framebuffer.OutputFrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.surface.Surface;
import com.jme3.vulkan.surface.Swapchain;
import com.jme3.vulkan.sync.BinarySemaphore;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.sync.TimelineSemaphore;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.vulkan.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class SimpleVulkanEngine implements Engine {

    private final Application app;
    private final FrameCycle frameCycle;
    private final List<LogicalFrame[]> frameHooks = new ArrayList<>();

    private VulkanInstance instance;
    private Surface surface;
    private LogicalDevice<GeneralPhysicalDevice> device;
    private MemoryAllocator allocator;
    private Swapchain swapchain;
    private CommandPool transientGraphicsPool;
    private OutputFrameBuffer outFrameBuffer;

    private DescriptorSet globalBindings;

    public SimpleVulkanEngine(Application app, int framesInFlight) {
        this.app = app;
        this.frameCycle = new FrameCycle(framesInFlight);
        initialize();
    }

    private void initialize() {

        instance = VulkanInstance.build(VulkanInstance.Version.v11, i -> {
            i.addGlfwExtensions();
            i.addDebugExtension();
            i.addLunarGLayer();
        });
        instance.createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);

        surface = new Surface(instance, app);

        device = LogicalDevice.build(instance, id -> new GeneralPhysicalDevice(instance, surface, id), d -> {
            d.addFilter(surface);
            d.addFilter(DeviceFilter.swapchain(surface));
            d.addCriticalExtension(Swapchain.EXTENSION_NAME);
            d.addCriticalExtension(KHRDynamicRendering.VK_KHR_DYNAMIC_RENDERING_EXTENSION_NAME);

            // for VMA
            d.addOptionalExtension(EXTMemoryBudget.VK_EXT_MEMORY_BUDGET_EXTENSION_NAME, 10f); // 50%
            d.addOptionalExtension(KHRBindMemory2.VK_KHR_BIND_MEMORY_2_EXTENSION_NAME, 10f); // 99%
            d.addOptionalExtension(KHRMaintenance4.VK_KHR_MAINTENANCE_4_EXTENSION_NAME, 10f); // 67%
            d.addOptionalExtension(KHRMaintenance5.VK_KHR_MAINTENANCE_5_EXTENSION_NAME, 10f); // 47%
            d.addOptionalExtension(KHRBufferDeviceAddress.VK_KHR_BUFFER_DEVICE_ADDRESS_EXTENSION_NAME, 10f); // 90%
            d.addOptionalExtension(EXTMemoryPriority.VK_EXT_MEMORY_PRIORITY_EXTENSION_NAME, 10f); // 25%
            d.addOptionalExtension(AMDDeviceCoherentMemory.VK_AMD_DEVICE_COHERENT_MEMORY_EXTENSION_NAME, 10f); // 9%
            d.addOptionalExtension(KHRExternalMemoryWin32.VK_KHR_EXTERNAL_MEMORY_WIN32_EXTENSION_NAME, 10f); // 21%
            d.addFeatureContainer(p -> VkPhysicalDeviceBufferAddressFeaturesEXT.calloc().pNext(p));
            d.addFeature(DeviceFeature.bufferAddressing(null)); // included in BUFFER_DEVICE_ADDRESS

            d.addOptionalExtension(EXTRobustness2.VK_EXT_ROBUSTNESS_2_EXTENSION_NAME, 1f); // completely optional
            d.addFeature(DeviceFeature.anisotropy(1f)); // completely optional
            d.addFeatureContainer(p -> VkPhysicalDeviceRobustness2FeaturesEXT.calloc().pNext(p));
            d.addFeature(DeviceFeature.nullDescriptor(1f)); // used for null shader resources

            d.addCriticalExtension(EXTDescriptorIndexing.VK_EXT_DESCRIPTOR_INDEXING_EXTENSION_NAME);
            d.addFeatureContainer(p -> VkPhysicalDeviceDescriptorIndexingFeatures.calloc().pNext(p));
            d.addFeature(DeviceFeature.partialDescriptorBinding(null)); // for bindless textures, 94%
            d.addFeature(DeviceFeature.runtimeDescriptorArray(null)); // for bindless textures, 94%
            d.addFeatureContainer(p -> VkPhysicalDeviceDynamicRenderingFeatures.calloc().pNext(p));
            d.addFeature(DeviceFeature.dynamicRendering(null)); // required!
        });

        allocator = new VmaMemoryAllocator(device);
        transientGraphicsPool = new CommandPool(device.getPhysicalDevice().getGraphics(), CommandPool.Create.Transient);

        swapchain = Swapchain.build(device, surface, s -> {
            s.addSupportedQueue(device.getPhysicalDevice().getGraphics());
            s.addSupportedQueue(device.getPhysicalDevice().getPresent());
            s.selectFormat(Swapchain.format(Format.BGRA8_SRGB, ColorSpace.SrgbNonlinear));
            s.selectMode(Swapchain.PresentMode.Mailbox);
            s.selectExtentByWindow();
            s.selectImageCount(frameCycle.count());
        });
        swapchain.setUpdater(new SwapchainUpdater());

        // the depth image matches the swapchain's extent, so it is created after the swapchain
        ImageView<EngineImage> renderDepth = createPresentDepth();
        TimelineSemaphore.SignalEvent initEvent = transientGraphicsPool.submit(CommandBuffer.Level.Primary, cmd -> {
            renderDepth.getImage().transitionLayout(cmd, EngineImage.Layout.DepthStencilAttachmentOptimal);
        }).getCompletionSignal().createEvent();

        outFrameBuffer = new OutputFrameBuffer(swapchain);

        initEvent.awaitSignal(3000L);
        outFrameBuffer.setDepthStencilTarget(RenderTarget.createDepthTarget(renderDepth));

    }

    private ImageView<EngineImage> createPresentDepth() {
        EngineImage depth = allocator.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setSize(swapchain.getExtent().x, swapchain.getExtent().y, 1)
                .setFormat(device.getPhysicalDevice().findSupportedFormat(
                        EngineImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                        Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt))
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(EngineImage.Role.DepthStencilAttachment));
        return new ImageView<>(depth, ImageView.Type.TwoDimensional, EngineImage.Aspect.Depth);
    }

    @Override
    public GpuBuffer createBuffer(BufferType type, int capacity, Flag<GpuBuffer.Role> roles) {
        return allocator.createBuffer(type, capacity, roles);
    }

    @Override
    public EngineImage createImage(ImageInfo info) {
        return allocator.createImage(info);
    }

    @Override
    public void runNextFrame(float tpf) {
        frameCycle.advance();
        for (LogicalFrame[] frames : frameHooks) {
            frames[frameCycle.current()].run(this, tpf);
        }
    }

    @Override
    public void addFrameHook(FrameFactory<?> factory) {
        LogicalFrame[] frames = new LogicalFrame[frameCycle.count()];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = factory.createFrame(i);
        }
        frameHooks.add(frames);
    }

    @Override
    public FrameCycle getFrameCycle() {
        return frameCycle;
    }

    public LogicalDevice<GeneralPhysicalDevice> getDevice() {
        return device;
    }

    @Override
    public BinarySemaphore createSemaphore() {
        return new BinarySemaphore(device);
    }

    @Override
    public TimelineSemaphore createTimelineSemaphore(long initialPayload) {
        return new TimelineSemaphore(device, initialPayload);
    }

    @Override
    public Fence createFence(boolean signaled) {
        return new Fence(device, signaled);
    }

    @Override
    public CommandPool createCommandPool(Queue queue, Flag<CommandPool.Create> flags) {
        switch (queue) {
            case Graphics: return new CommandPool(device.getPhysicalDevice().getGraphics(), flags);
            case Compute: return new CommandPool(device.getPhysicalDevice().getCompute(), flags);
            default: throw new UnsupportedOperationException("Unsupported queue: " + queue);
        }
    }

    public CommandPool getTransientGraphicsPool() {
        return transientGraphicsPool;
    }

    @Override
    public void presentRenderedFrame(Swapchain.PresentImage image, Semaphore... waits) {
        swapchain.present(device.getPhysicalDevice().getPresent(), image, waits);
    }

    @Override
    public OutputFrameBuffer getOutputFrameBuffer() {
        return outFrameBuffer;
    }

    private class SwapchainUpdater implements Consumer<Swapchain> {

        private final TimelineSemaphore wait = new TimelineSemaphore(device);

        @Override
        public void accept(Swapchain swapchain) {
            swapchain.update();
            ImageView<EngineImage> depth = createPresentDepth();
            CommandBuffer cmd = transientGraphicsPool.allocate(CommandBuffer.Level.Primary);
            cmd.beginRecording();
            depth.getImage().transitionLayout(cmd, EngineImage.Layout.DepthStencilAttachmentOptimal);
            TimelineSemaphore.SignalEvent event = cmd.signalEvent(wait);
            cmd.endRecording();
            cmd.submit();
            event.awaitSignal(1000L);
            RenderTarget<ImageView<?>> old = outFrameBuffer.getDepthStencilTarget();
            outFrameBuffer.setDepthStencilTarget(RenderTarget.createDepthTarget(depth));
            if (old != null) {
                old.getView().getImage().destroy(); // also destroys the old view
            }
        }

    }

}
