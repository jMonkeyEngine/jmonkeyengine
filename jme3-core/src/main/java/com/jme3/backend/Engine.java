package com.jme3.backend;

import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.descriptors.DescriptorPlaceholders;
import com.jme3.vulkan.descriptors.DescriptorPool;
import com.jme3.vulkan.descriptors.DescriptorSetLayout;
import com.jme3.vulkan.descriptors.PoolSize;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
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
