package com.jme3.vulkan;

import com.jme3.font.plugins.BitmapFontLoader;
import com.jme3.asset.AssetManager;
import com.jme3.backend.Engine;
import com.jme3.backend.FrameScheduler;
import com.jme3.backend.Presenter;
import com.jme3.descriptors.DescriptorPlaceholders;
import com.jme3.descriptors.DescriptorPool;
import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.descriptors.PoolSize;
import com.jme3.image.*;
import com.jme3.asset.assimp.AssimpSceneLoader;
import com.jme3.sync.BinarySemaphore;
import com.jme3.sync.Fence;
import com.jme3.sync.TimelineSemaphore;
import com.jme3.texture.plugins.VulkanStbImageLoader;
import com.jme3.vulkan.image.VulkanKTXLoader;
import com.jme3.texture.plugins.VulkanWebpImageLoader;
import com.jme3.buffer.BufferType;
import com.jme3.vulkan.alloc.VmaMemoryAllocator;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.vulkan.commands.VulkanCommandPool;
import com.jme3.vulkan.descriptors.*;
import com.jme3.vulkan.devices.DeviceFeature;
import com.jme3.vulkan.devices.GeneralPhysicalDevice;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.formats.Format;
import com.jme3.image.ColorSwizzle;
import com.jme3.vulkan.image.VulkanImageView;
import com.jme3.vulkan.image.VulkanSampler;
import com.jme3.vulkan.images.newimage.*;
import com.jme3.shader.ShaderModule;
import com.jme3.shader.ShaderStage;
import com.jme3.vulkan.shader.VulkanShaderModule;
import com.jme3.pipeline.PipelineLayout;
import com.jme3.pipeline.PushConstantRange;
import com.jme3.vulkan.pipeline.VulkanPipelineLayout;
import com.jme3.vulkan.window.surface.Swapchain;
import com.jme3.vulkan.window.surface.SwapchainPresenter;
import com.jme3.vulkan.sync.*;
import com.jme3.util.Flag;
import com.jme3.vulkan.window.SdlVulkanWindow;
import com.jme3.vulkan.window.VulkanWindow;
import com.jme3.window.Window;
import org.lwjgl.vulkan.*;

import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A Vulkan {@link Engine} with a device that can render and present to SDL
 * windows.
 *
 * <p>The device is created on construction, before any window exists, so it
 * survives window restarts. Its present queue is chosen with SDL's
 * presentation support query instead of a surface; whether a window's surface
 * supports a usable format and present mode is checked when a
 * {@link SwapchainPresenter} builds its swapchain.</p>
 *
 * <p>If no device has the extensions and features the engine requires, such as dynamic
 * rendering, the engine is not {@link #isSupported() supported}, and creates nothing.</p>
 *
 * <p>The engine does not own the {@link VulkanInstance}, which must outlive it.</p>
 */
public class SimpleVulkanEngine implements Engine {

    private static final Logger LOGGER = Logger.getLogger(SimpleVulkanEngine.class.getName());

    private final LogicalDevice<GeneralPhysicalDevice> device;
    private final VmaMemoryAllocator allocator;
    private final DescriptorPlaceholders placeholders;

    /**
     * Creates the device and allocator, and registers loaders creating the engine's images and
     * scenes with {@code assetManager}. If no device supports what the engine requires, nothing
     * is created or registered, and {@link #isSupported()} returns false. Must be called on the
     * main thread if no SDL window exists yet, since SDL is then initialized temporarily to
     * choose the present queue.
     *
     * @param instance the instance to create the device with; must have the
     *                 SDL extensions enabled
     * @param assetManager asset manager to register the engine's loaders with
     */
    public SimpleVulkanEngine(VulkanInstance instance, AssetManager assetManager) {
        device = createDevice(instance);
        if (device == null) {
            allocator = null;
            placeholders = null;
            return;
        }
        allocator = new VmaMemoryAllocator(device);
        placeholders = new DescriptorPlaceholders(this);
        assetManager.registerLoader(() -> new AssimpSceneLoader(this), "gltf", "glb", "fbx", "stl");
        assetManager.registerLoader(() -> new VulkanStbImageLoader(this),
                "jpg", "jpeg", "png", "gif", "bmp", "tga", "psd", "hdr");
        assetManager.registerLoader(() -> new VulkanWebpImageLoader(this), "webp");
        assetManager.registerLoader(() -> new BitmapFontLoader(this), "fnt");
        assetManager.registerLoader(() -> new VulkanKTXLoader(this), "ktx", "ktx2");
    }

    /**
     * Creates a device with the extensions and features the engine requires.
     *
     * @return the device, or null if no device supports them
     */
    private static LogicalDevice<GeneralPhysicalDevice> createDevice(VulkanInstance instance) {
        try {
            return SdlVulkanWindow.withSdl(() -> LogicalDevice.build(instance, id -> new GeneralPhysicalDevice(instance, id), d -> {
                d.addCriticalExtension(Swapchain.EXTENSION_NAME);
                d.addCriticalExtension(KHRDynamicRendering.VK_KHR_DYNAMIC_RENDERING_EXTENSION_NAME);

                // for VMA
                VmaMemoryAllocator.addExtensions(d, 10f);
                d.addFeatureContainer(p -> VkPhysicalDeviceBufferDeviceAddressFeatures.calloc().sType$Default().pNext(p));
                d.addFeature(DeviceFeature.bufferAddressing(null)); // included in BUFFER_DEVICE_ADDRESS

                d.addOptionalExtension(EXTRobustness2.VK_EXT_ROBUSTNESS_2_EXTENSION_NAME, 1f); // completely optional
                d.addFeature(DeviceFeature.anisotropy(1f)); // completely optional
                d.addFeatureContainer(p -> VkPhysicalDeviceRobustness2FeaturesEXT.calloc().sType$Default().pNext(p));
                d.addFeature(DeviceFeature.nullDescriptor(1f)); // used for null shader resources

                d.addCriticalExtension(EXTDescriptorIndexing.VK_EXT_DESCRIPTOR_INDEXING_EXTENSION_NAME);
                d.addFeatureContainer(p -> VkPhysicalDeviceDescriptorIndexingFeatures.calloc().sType$Default().pNext(p));
                d.addFeature(DeviceFeature.partialDescriptorBinding(null)); // for bindless textures, 94%
                d.addFeature(DeviceFeature.runtimeDescriptorArray(null)); // for bindless textures, 94%
                d.addFeatureContainer(p -> VkPhysicalDeviceDynamicRenderingFeatures.calloc().sType$Default().pNext(p));
                d.addFeature(DeviceFeature.dynamicRendering(null)); // required!
                d.addFeatureContainer(p -> VkPhysicalDeviceTimelineSemaphoreFeatures.calloc().sType$Default().pNext(p));
                d.addFeature(DeviceFeature.timelineSemaphore(null)); // required by every command buffer's completion signal
            }));
        } catch (RuntimeException e) {
            LOGGER.log(Level.INFO, "No Vulkan device supports what the engine requires.", e);
            return null;
        }
    }

    /**
     * @return true if a device with the extensions and features the engine requires was created
     */
    @Override
    public boolean isSupported() {
        return device != null;
    }

    /**
     * Returns the device, for code that needs Vulkan objects the engine does
     * not create, such as a {@link SwapchainPresenter}.
     *
     * @return the device
     */
    public LogicalDevice<GeneralPhysicalDevice> getDevice() {
        return device;
    }

    @Override
    public Presenter createPresenter(FrameScheduler scheduler, Window window) {
        return new SwapchainPresenter(device, (VulkanWindow)window, scheduler.getCycle().count());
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
    public GpuBuffer allocateStaging(CommandBuffer cmd, int capacity) {
        return allocator.allocateStaging(cmd, capacity);
    }

    @Override
    public int getMinUniformOffsetAlignment() {
        return allocator.getMinUniformOffsetAlignment();
    }

    @Override
    public int getMinStorageOffsetAlignment() {
        return allocator.getMinStorageOffsetAlignment();
    }

    @Override
    public BinarySemaphore createSemaphore() {
        return new VulkanBinarySemaphore(device);
    }

    @Override
    public TimelineSemaphore createTimelineSemaphore(long initialPayload) {
        return new VulkanTimelineSemaphore(device, initialPayload);
    }

    @Override
    public Fence createFence(boolean signaled) {
        return new VulkanFence(device, signaled);
    }

    @Override
    public CommandPool createCommandPool(Queue queue, Flag<CommandPool.Create> flags) {
        switch (queue) {
            case Graphics: return new VulkanCommandPool(device.getPhysicalDevice().getGraphics(), flags);
            case Compute: return new VulkanCommandPool(device.getPhysicalDevice().getCompute(), flags);
            default: throw new UnsupportedOperationException("Unsupported queue: " + queue);
        }
    }

    @Override
    public ShaderModule createShaderModule(ShaderStage stage, String source) {
        return new VulkanShaderModule(device, stage, source, stage.name());
    }

    @Override
    public Sampler createSampler(SamplerInfo info) {
        return new VulkanSampler(device, info);
    }

    @Override
    public ImageView createImageView(EngineImage image, ImageView.Type type, Format format, ColorSwizzle swizzle,
                                     Flag<EngineImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                                     int baseArrayLayer, int arrayLayers) {
        return new VulkanImageView(device, image, type, format, swizzle, aspects,
                baseMipLevel, mipLevels, baseArrayLayer, arrayLayers);
    }

    @Override
    public DescriptorSetLayout.Builder createDescriptorSetLayout() {
        return VulkanDescriptorSetLayout.build(device);
    }

    @Override
    public DescriptorPool createDescriptorPool(int sets, Flag<DescriptorPool.Create> flags, PoolSize... sizes) {
        return new VulkanDescriptorPool(device, sets, flags, sizes);
    }

    @Override
    public DescriptorPlaceholders getDescriptorPlaceholders() {
        return placeholders;
    }

    @Override
    public PipelineLayout createPipelineLayout(List<DescriptorSetLayout> descriptors, List<PushConstantRange> pushConstants) {
        return new VulkanPipelineLayout(device, descriptors, pushConstants);
    }

    @Override
    public void waitIdle() {
        device.waitIdle();
    }

    @Override
    public void destroy() {
        if (device == null) {
            return;
        }
        device.waitIdle();
        placeholders.destroy();
        allocator.destroy();
        device.destroy();
    }

    @Override
    public Optional<Format> findSupportedFormat(EngineImage.Tiling tiling, Flag<FormatFeature> features, Format... options) {
        return device.getPhysicalDevice().findSupportedFormat(tiling, features, options);
    }



}
