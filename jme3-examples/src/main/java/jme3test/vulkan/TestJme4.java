package jme3test.vulkan;

import com.jme3.app.SimpleApplication;
import com.jme3.backend.Engine;
import com.jme3.backend.FrameFactory;
import com.jme3.backend.LogicalFrame;
import com.jme3.backend.SimpleVulkanEngine;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.Camera;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.renderer.camera.PerspectiveCamera;
import com.jme3.scene.shape.Box;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.material.experimental.PBRTechnique;
import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.components.BaseColor;
import com.jme3.vulkan.surface.Swapchain;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.util.Flag;

public class TestJme4 extends SimpleApplication implements FrameFactory<TestJme4.Frame> {

    private Engine engine;
    private CommandPool graphicsPool;

    private ViewPort viewport;

    public static void main(String[] args) {
        TestJme4 app = new TestJme4();
        app.start();
    }

    @Override
    public void simpleInitApp() {

        engine = new SimpleVulkanEngine(this, 3);
        engine.addFrameHook(this);
        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, Flag.empty());

        Scene scene = new Scene();
        Node box = scene.createNode();
        box.makeRoot();
        box.setMesh(new Box(1f, 1f, 1f));
        box.setTag("unshaded");
        box.set(BaseColor.class, ColorRGBA.Blue);

        Camera cam = new PerspectiveCamera();
        viewport = new ViewPort(cam, new ViewPortArea(1024, 1024));
        viewport.setScene(scene);
        viewport.setOutputFrameBuffer(engine.getOutputFrameBuffer());

        scene.getOrCreateTechnique(PBRTechnique.class, s -> new PBRTechnique(s, engine, 1));

    }

    @Override
    public void simpleUpdate(float tpf) {
        engine.runNextFrame(tpf);
    }

    @Override
    public Engine getEngine() {
        return engine;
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
            render();
            present.transitionLayout(graphics, EngineImage.Layout.PresentSrc);
            graphics.await(imageAcquired, PipelineStage.ColorAttachmentOutput);
            graphics.signal(renderComplete);
            graphics.endRecording();
            graphics.submit(inFlight);
            engine.presentRenderedFrame(present, renderComplete);
        }

        private void render() {
            viewport.render(graphics, PBRTechnique.class);
        }

    }

}
