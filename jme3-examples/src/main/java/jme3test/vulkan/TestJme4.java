package jme3test.vulkan;

import com.jme3.app.App;
import com.jme3.app.AppRunner;
import com.jme3.app.WindowedAppRunner;
import com.jme3.backend.*;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.camera.PerspectiveCamera;
import com.jme3.mesh.shape.Box;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.SimpleVulkanEngine;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.VulkanLogger;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.commands.Commands;
import com.jme3.formats.Format;
import com.jme3.image.EngineImage;
import com.jme3.image.ImageInfo;
import com.jme3.image.ImageView;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.pipeline.PipelineStage;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.BaseColor;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.vulkan.window.SdlVulkanWindow;
import com.jme3.window.*;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TestJme4 implements App, WindowListener, FrameGenerator<TestJme4.Frame> {

    private static final Logger LOGGER = Logger.getLogger(TestJme4.class.getName());

    private static final int FRAMES_IN_FLIGHT = 3;

    private final VulkanInstance instance;
    private final SdlVulkanWindow window;

    // created on the loop thread once the window exists, and destroyed with the app
    private SimpleVulkanEngine engine;
    private Presenter presenter;
    private FrameScheduler frames;
    private CommandPool graphicsPool;
    private Format depthFormat;

    private ViewPort viewport;

    public static void main(String[] args) {
        VulkanInstance instance = VulkanInstance.build(VulkanInstance.Version.v13, i -> {
            i.addSdlExtensions();
            i.addDebugExtension();
            i.addLunarGLayer();
        });
        instance.createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);

        SdlVulkanWindow window = new SdlVulkanWindow(instance);
        WindowedAppRunner runner = new WindowedAppRunner(window);
        runner.addApp(new TestJme4(instance, window));
        runner.start(false);
    }

    /**
     * @param instance the instance to render with; the app takes ownership of it,
     *                 and destroys it when the app is destroyed
     * @param window the window to present to, created with {@code instance}
     */
    public TestJme4(VulkanInstance instance, SdlVulkanWindow window) {
        this.instance = instance;
        this.window = window;
        window.addListener(this);
    }

    @Override
    public void initialize(AppRunner runner) {

        engine = new SimpleVulkanEngine(instance);
        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        depthFormat = engine.getDevice().getPhysicalDevice().findSupportedFormat(
                EngineImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt);
        frames = new FrameScheduler(engine, FRAMES_IN_FLIGHT);
        frames.add(this);
        presenter = engine.createPresenter(frames, window);

        Scene scene = new Scene();
        Node box = scene.createNode();
        box.makeRoot();
        box.setMesh(new Box(engine, 1f, 1f, 1f));
        box.setTag(UnshadedTechnique.TAG);
        box.set(BaseColor.class, ColorRGBA.Blue);

        PerspectiveCamera cam = new PerspectiveCamera();
        cam.setPerspective(90f, 1f, 0.1f, 100f);
        cam.setLocation(0f, 0f, -5f);
        cam.lookAtDirection(Vector3f.UNIT_Z, Vector3f.UNIT_Y);
        viewport = new ViewPort(cam, new ViewPortArea(window.getFramebufferWidth(), window.getFramebufferHeight()));
        viewport.setScene(scene);

        scene.getOrCreateTechnique(UnshadedTechnique.class, s -> new UnshadedTechnique(s, engine, frames.getCycle(), 1));

    }

    @Override
    public void update(AppRunner runner) {
        frames.runFrame(runner.getTimer().getTimePerFrame());
    }

    /**
     * Destroys the backend. Called on the loop thread before the window is
     * destroyed: the presenter destroys its swapchain itself, and the
     * instance's destruction is deferred until the window has destroyed its
     * surface.
     */
    @Override
    public void destroy(AppRunner runner) {
        if (engine == null) {
            return;
        }
        engine.waitIdle();
        ResourceLifecycle.flush();
    }

    @Override
    public void requestClose(AppRunner runner) {
        runner.stop(false);
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {
        LOGGER.log(Level.SEVERE, "Uncaught exception thrown in " + thread, error);
    }

    @Override
    public Frame createFrame(int index) {
        return new Frame();
    }

    private RenderTarget<ImageView<?>> createDepthTarget(int width, int height) {
        EngineImage image = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setSize(width, height, 1)
                .setFormat(depthFormat)
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(EngineImage.Role.DepthStencilAttachment));
        return RenderTarget.createDepthTarget(new ImageView<>(image, ImageView.Type.TwoDimensional, EngineImage.Aspect.Depth));
    }

    @Override
    public void windowCreated() {}

    @Override
    public void windowDestroying() {}

    @Override
    public void reshape(int width, int height) {
        viewport.getArea().setSize(width, height);
    }

    @Override
    public void rescale(float xScale, float yScale) {}

    @Override
    public void gainFocus() {}

    @Override
    public void loseFocus() {}

    @Override
    public void handleWindowError(Throwable t) {
        LOGGER.log(Level.SEVERE, "Window error", t);
    }

    public class Frame implements LogicalFrame {

        private final CommandBuffer graphics = graphicsPool.allocate(CommandBuffer.Level.Primary);
        private final Semaphore imageAcquired = engine.createSemaphore();
        private final Semaphore renderComplete = engine.createSemaphore();
        private final Fence inFlight = engine.createFence(true);
        private final FrameBuffer<ImageView<?>> fbo = new FrameBuffer<>();
        private final RenderTarget<ImageView<?>> colorTarget = RenderTarget.createColorTarget(null);

        public Frame() {
            fbo.addColorTarget(colorTarget);
        }

        @Override
        public void run(Engine engine, float tpf) {
            if (!presenter.isAvailable()) {
                return;
            }
            inFlight.block(TimeUnit.SECONDS.toMillis(5));
            Optional<ImageView<?>> acquired = presenter.acquireNextImage(imageAcquired, 5000L);
            if (acquired.isEmpty()) {
                return;
            }
            inFlight.reset();
            colorTarget.setView(acquired.get());
            updateDepthTarget();
            EngineImage present = acquired.get().getImage();
            viewport.setOutputFrameBuffer(fbo);
            graphics.reset();
            graphics.beginRecording();
            try (Commands.Session s = Commands.start(graphics)) {
                viewport.render(graphics, UnshadedTechnique.class);
                present.transitionLayout(graphics, EngineImage.Layout.PresentSrc);
                graphics.await(imageAcquired, PipelineStage.ColorAttachmentOutput);
                graphics.signal(renderComplete);
            }
            graphics.endRecording();
            graphics.submit(inFlight);
            presenter.present(present, renderComplete);
        }

        private void updateDepthTarget() {
            RenderTarget<ImageView<?>> depth = fbo.getDepthStencilTarget();
            if (depth != null && depth.getWidth() == colorTarget.getWidth() && depth.getHeight() == colorTarget.getHeight()) {
                return;
            }
            if (depth != null) {
                depth.getView().getImage().destroy(); // also destroys the view
            }
            fbo.setDepthStencilTarget(createDepthTarget(colorTarget.getWidth(), colorTarget.getHeight()));
        }

    }

}
