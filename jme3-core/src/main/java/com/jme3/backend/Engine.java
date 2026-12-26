package com.jme3.backend;

import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.descriptors.DescriptorPlaceholders;
import com.jme3.vulkan.descriptors.DescriptorPool;
import com.jme3.vulkan.descriptors.DescriptorSetLayout;
import com.jme3.vulkan.descriptors.PoolSize;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.images.newimage.SamplerInfo;
import com.jme3.vulkan.material.shader.ShaderModule;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.PushConstantRange;
import com.jme3.vulkan.shadergen.Shader;
import com.jme3.vulkan.sync.BinarySemaphore;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.TimelineSemaphore;
import com.jme3.vulkan.util.Flag;
import com.jme3.window.Window;

import java.util.List;
import java.util.Optional;

/**
 * A graphics backend: sets up the device, creates resources on it, and
 * destroys it.
 *
 * <p>The engine knows nothing about windows, presentation or frame
 * scheduling; see {@link Presenter} and {@link FrameScheduler} for those.</p>
 */
public interface Engine extends MemoryAllocator {

    /**
     * Device queues that command pools can submit to.
     */
    enum Queue {

        Graphics,
        Compute

    }

    /**
     * Returns whether this system supports everything the engine cannot work without, such as
     * the device extensions and features it requires. Query this before using the engine: an
     * engine that is not supported has created nothing, and {@link #destroy()} is the only other
     * method that may be called on it.
     *
     * @return true if the engine can be used
     */
    boolean isSupported();

    Presenter createPresenter(FrameScheduler scheduler, Window window);

    /**
     * Creates a command pool whose command buffers are submitted to {@code queue}. The pool is
     * owned by the caller.
     *
     * @param queue queue the pool's command buffers are submitted to
     * @param flags pool creation flags
     * @return new command pool
     */
    CommandPool createCommandPool(Queue queue, Flag<CommandPool.Create> flags);

    /**
     * @return new binary semaphore
     */
    BinarySemaphore createSemaphore();

    /**
     * @param initialPayload initial payload value, which is also the initial target payload
     * @return new timeline semaphore
     */
    TimelineSemaphore createTimelineSemaphore(long initialPayload);

    /**
     * @param signaled true to create the fence already signaled, so the first wait on it returns
     *                 immediately
     * @return new fence
     */
    Fence createFence(boolean signaled);

    DescriptorSetLayout.Builder createDescriptorSetLayout();

    DescriptorPool createDescriptorPool(int sets, Flag<DescriptorPool.Create> flags, PoolSize... sizes);

    default DescriptorPool createDescriptorPool(int sets, PoolSize... sizes) {
        return createDescriptorPool(sets, Flag.empty(), sizes);
    }

    /**
     * Gets the placeholder resources written to descriptors that no resource was supplied for.
     * They are owned by this engine and destroyed with it.
     *
     * @return descriptor placeholders
     */
    DescriptorPlaceholders getDescriptorPlaceholders();

    PipelineLayout createPipelineLayout(List<DescriptorSetLayout> descriptors, List<PushConstantRange> pushConstants);

    default PipelineLayout createPipelineLayout(Shader shader) {
        return createPipelineLayout(shader.getSetLayouts(), shader.getPushConstantRanges());
    }

    /**
     * Compiles one shader stage for this engine's graphics API. The module is owned by the
     * caller.
     *
     * @param stage single stage the source is for
     * @param source GLSL source of the stage, with a {@code main} entry point
     * @return new shader module
     * @throws RuntimeException if {@code source} fails to compile
     */
    ShaderModule createShaderModule(ShaderStage stage, String source);

    /**
     * Creates a sampler for this engine's graphics API. The sampler is owned by the caller.
     *
     * @param info sampling parameters; not referenced after creation
     * @return new sampler
     */
    Sampler createSampler(SamplerInfo info);

    /**
     * Creates a view of a range of {@code image} for this engine's graphics API. The view is a
     * dependent of the image, so destroying the image also destroys the view.
     *
     * @param image image to view, created by this engine
     * @param type view type
     * @param format format to interpret the image as, which must be compatible with the image's
     *               format; differing formats require {@link EngineImage.Create#MutableFormat}
     * @param swizzle remapping of color components
     * @param aspects aspects to view
     * @param baseMipLevel first mip level viewed
     * @param mipLevels number of mip levels viewed
     * @param baseArrayLayer first array layer viewed
     * @param arrayLayers number of array layers viewed
     * @return new view
     * @throws IllegalArgumentException if {@code image} is not of this engine's graphics API
     */
    ImageView createImageView(EngineImage image, ImageView.Type type, Format format, ColorSwizzle swizzle,
                              Flag<EngineImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                              int baseArrayLayer, int arrayLayers);

    /**
     * Creates a view that sees every mip level, array layer and aspect of {@code image}, with
     * the {@link ImageView.Type#of(EngineImage) detected} view type.
     *
     * @param image image to view, created by this engine
     * @return new view, destroyed along with the image
     */
    default ImageView createImageView(EngineImage image) {
        return createImageView(image, ImageView.Type.of(image));
    }

    /**
     * Creates a view of {@code type} that sees every mip level, array layer and aspect of
     * {@code image}.
     *
     * @param image image to view, created by this engine
     * @param type view type
     * @return new view, destroyed along with the image
     */
    default ImageView createImageView(EngineImage image, ImageView.Type type) {
        return createImageView(image, type, image.getFormat().getAspects().getImageAspect());
    }

    /**
     * Creates a view of {@code type} that sees every mip level and array layer of {@code image},
     * but only {@code aspects}, such as only the depth aspect of a depth/stencil image.
     *
     * @param image image to view, created by this engine
     * @param type view type
     * @param aspects aspects to view
     * @return new view, destroyed along with the image
     */
    default ImageView createImageView(EngineImage image, ImageView.Type type, Flag<EngineImage.Aspect> aspects) {
        return createImageView(image, type, image.getFormat(), ColorSwizzle.NORMAL, aspects,
                0, image.getMipLevels(), 0, image.getArrayLayers());
    }

    Optional<Format> findSupportedFormat(EngineImage.Tiling tiling, Flag<FormatFeature> features, Format... options);

    /**
     * Blocks until the device has finished all submitted work.
     */
    void waitIdle();

    /**
     * Destroys the device and everything created on it. Presenters and frame
     * schedulers using this engine must be destroyed first.
     */
    void destroy();

}
