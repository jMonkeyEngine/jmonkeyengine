package com.jme3.backend;

import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.surface.Swapchain;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;

/**
 * Objects and per-frame logic for one frame in flight, created by a {@link FrameFactory}
 * {@link Engine#addFrameHook(FrameFactory) hooked} into an engine.
 */
public interface LogicalFrame {

    /**
     * Runs this frame. Called once each time the engine runs a frame while this is the frame object
     * for the current frame in flight.
     *
     * @param engine engine running the frame
     * @param tpf time per frame
     */
    void run(Engine engine, float tpf);

    /**
     * Acquires a swapchain image, transitions it for presentation, and presents it. Hook it with
     * {@code engine.addFrameHook(new LogicalFrame.Test(engine))}.
     */
    class Test implements FrameFactory<Test.Frame> {

        private final Engine engine;
        private final CommandPool graphicsPool;

        public Test(Engine engine) {
            this.engine = engine;
            this.graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        }

        @Override
        public Frame createFrame(int index) {
            return new Frame();
        }

        public class Frame implements LogicalFrame {

            private final CommandBuffer graphics = graphicsPool.allocate(CommandBuffer.Level.Primary);
            private final Semaphore imageAcquired = engine.createSemaphore();
            private final Semaphore renderComplete = engine.createSemaphore();
            private final Fence inFlight = engine.createFence(true);

            @Override
            public void run(Engine engine, float tpf) {
                inFlight.block(5000L);
                Swapchain.PresentImage present = engine.getOutputFrameBuffer().acquireNextTarget(imageAcquired, null, 5000L);
                if (present == null) {
                    return;
                }
                inFlight.reset();
                graphics.reset();
                graphics.beginRecording();
                present.transitionLayout(graphics, EngineImage.Layout.PresentSrc);
                graphics.await(imageAcquired, PipelineStage.ColorAttachmentOutput);
                graphics.signal(renderComplete);
                graphics.endRecording();
                graphics.submit(inFlight);
                engine.presentRenderedFrame(present, renderComplete);
            }

        }

    }

}
