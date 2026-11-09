package com.jme3.backend;

import com.jme3.vulkan.buffer.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.descriptors.DescriptorPool;
import com.jme3.vulkan.descriptors.DescriptorSetLayout;
import com.jme3.vulkan.descriptors.PoolSize;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.PushConstantRange;
import com.jme3.vulkan.pipeline.framebuffer.OutputFrameBuffer;
import com.jme3.vulkan.surface.Swapchain;
import com.jme3.vulkan.sync.BinarySemaphore;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.sync.TimelineSemaphore;
import com.jme3.vulkan.util.Flag;

import java.util.List;

public interface Engine extends MemoryAllocator {

    /**
     * Device queues that command pools can submit to.
     */
    enum Queue {

        Graphics,
        Compute

    }

    void runNextFrame(float tpf);

    OutputFrameBuffer getOutputFrameBuffer();

    void presentRenderedFrame(Swapchain.PresentImage image, Semaphore... waits);

    /**
     * Hooks into the update loop. {@code factory} immediately creates one frame object for each
     * frame in flight, and from then on each {@link #runNextFrame(float) frame} runs the frame
     * object for the current frame in flight. Hooks run in the order they were added.
     *
     * @param factory creates the frame objects
     */
    void addFrameHook(FrameFactory<?> factory);

    /**
     * Gets the cycle of frames in flight, which {@link #runNextFrame(float)} advances before
     * running any frame hook. Advancing records the frame that last used the new slot as
     * completed, so a hook must wait for its previous work in that slot (e.g. on a fence) before
     * using resources that rely on {@link FrameCycle#completed()}.
     *
     * @return frame cycle
     */
    FrameCycle getFrameCycle();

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

    PipelineLayout createPipelineLayout(List<DescriptorSetLayout> descriptors, List<PushConstantRange> pushConstants);

}
