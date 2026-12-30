package com.jme3.vulkan;

import com.jme3.app.App;
import com.jme3.app.AppRunner;
import com.jme3.app.WindowedAppRunner;
import com.jme3.asset.AssetManager;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.asset.plugins.ClasspathLocator;
import com.jme3.backend.Engine;
import com.jme3.backend.FrameScheduler;
import com.jme3.backend.LogicalFrame;
import com.jme3.backend.PresentTarget;
import com.jme3.backend.Presenter;
import com.jme3.camera.FlyCamAppState;
import com.jme3.camera.PerspectiveCamera;
import com.jme3.camera.ViewPort;
import com.jme3.camera.ViewPortArea;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.commands.Commands;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.image.FormatFeature;
import com.jme3.image.ImageInfo;
import com.jme3.image.ImageView;
import com.jme3.input.InputManager;
import com.jme3.material.pbr.PBRTechnique;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.pipeline.PipelineStage;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.scene.Scene;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.util.Flag;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.window.SdlVulkanWindow;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base of simple applications that draw only with Vulkan: a Vulkan instance and engine, an SDL
 * window, a scene with the PBR and unshaded techniques, and a fly camera.
 * <p>
 * Unlike {@code com.jme3.agnostic.SimpleApplication}, there is no OpenGL fallback, so the
 * application does not depend on jme3-opengl, and it has direct access to the
 * {@link VulkanInstance} and {@link VulkanEngine}. {@link #configureInstance} and
 * {@link #createEngine} customize how they are created.
 * <p>
 * Subclasses implement {@link #appInit} and {@link #appUpdate}, and may override
 * {@link #appRender} to draw other than the scene's PBR and unshaded geometry.
 */
public abstract class VulkanApplication implements App {

    private static final Logger logger = Logger.getLogger(VulkanApplication.class.getName());

    /**
     * Number of frames recorded while earlier ones are still drawing.
     */
    private static final int FRAMES_IN_FLIGHT = 3;

    /** Vulkan instance; created when the application starts. */
    protected VulkanInstance instance;
    /** Engine the application draws with; created when the application starts. */
    protected VulkanEngine engine;
    /** Viewport rendering {@link #scene} from {@link #cam}. */
    protected ViewPort viewPort;
    /** Camera of {@link #viewPort}. */
    protected PerspectiveCamera cam;
    /** Scene drawn each frame. */
    protected Scene scene;
    /** Input manager reading the window's input. */
    protected InputManager inputManager;
    /** Asset manager of the application. */
    protected final AssetManager assetManager = new DesktopAssetManager();

    private SdlVulkanWindow window;
    private FrameScheduler scheduler;
    private Presenter presenter;
    private CommandPool graphicsPool;
    private Format depthFormat;

    /**
     * Starts the application. Must be called on the main thread, and returns once the
     * application stops.
     *
     * @throws IllegalStateException         if already started
     * @throws UnsupportedOperationException if the system does not support the Vulkan engine,
     *                                       such as having no device with dynamic rendering
     * @throws RuntimeException              if the Vulkan instance cannot be created, such as when
     *                                       there is no Vulkan driver
     */
    public void start() {
        if (instance != null) {
            throw new IllegalStateException("Application already started.");
        }
        Optional<VulkanInstance> inst = VulkanInstance.build(VulkanInstance.Version.v13, b -> {
            b.setApplicationName(getClass().getSimpleName());
            configureInstance(b);
        });
        if (inst.isEmpty()) {
            throw new UnsupportedOperationException("Failed to initialize vulkan.");
        }
        this.instance = inst.get();
        try {
            instance.createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);
            engine = createEngine(instance);
            if (!engine.isSupported()) {
                throw new UnsupportedOperationException("The system does not support the Vulkan engine; see the log for why.");
            }
        } catch (RuntimeException | Error e) {
            if (engine != null) {
                engine.destroy();
                engine = null;
            }
            instance.destroy();
            ResourceLifecycle.close();
            throw e;
        }
        window = new SdlVulkanWindow(instance);
        AppRunner runner = new WindowedAppRunner(window, this);
        runner.start(false);
    }

    /**
     * Configures the Vulkan instance before it is created. By default, requests Vulkan 1.3, the
     * extensions SDL windows need, the debug utilities extension, and the Khronos validation
     * layer if it is installed. Overrides that add to the configuration should call this.
     *
     * @param builder builder of the instance
     */
    protected void configureInstance(VulkanInstance.Builder builder) {
        builder.addSdlExtensions();
        builder.addDebugExtension();
        builder.addLunarGLayer();
    }

    /**
     * Creates the engine for the instance. The engine registers the image, font and model
     * loaders with the {@link #assetManager}.
     *
     * @param instance Vulkan instance
     * @return engine to draw with, which is destroyed if it is not {@link Engine#isSupported() supported}
     */
    protected VulkanEngine createEngine(VulkanInstance instance) {
        return new VulkanEngine(instance, assetManager);
    }

    /**
     * Initializes the application, after the window and engine are created and the scene, camera
     * and viewport are set up.
     *
     * @param runner runner of the application
     */
    protected abstract void appInit(AppRunner runner);

    /**
     * Updates the application once per frame, before the scene's controls are updated and the
     * frame is rendered.
     *
     * @param runner runner of the application
     */
    protected abstract void appUpdate(AppRunner runner);

    /**
     * Records the commands that draw a frame into the viewport's output frame buffer. By
     * default, renders the scene's PBR and unshaded geometry.
     *
     * @param cmd command buffer of the frame
     */
    protected void appRender(CommandBuffer cmd) {
        viewPort.render(cmd, PBRTechnique.class, UnshadedTechnique.class);
    }

    @Override
    public void initialize(AppRunner runner) {

        assetManager.registerLocator(ClasspathLocator::new);
        inputManager = new InputManager(window);
        runner.addApp(inputManager);

        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        // commands recorded outside a command session go to temporary buffers, from a pool per thread
        Commands.setTemporaryPools(() -> engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer)));
        depthFormat = engine.findSupportedFormat(GpuImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt).orElseThrow();
        scheduler = new FrameScheduler(engine, FRAMES_IN_FLIGHT);
        presenter = engine.createPresenter(scheduler, window);
        scheduler.add(i -> new Frame());

        scene = new Scene();
        scene.getOrCreateTechnique(PBRTechnique.class, s -> new PBRTechnique(s, engine, scheduler.getCycle(), 32));
        scene.getOrCreateTechnique(UnshadedTechnique.class, s -> new UnshadedTechnique(s, engine, scheduler.getCycle(), 32));

        cam = new PerspectiveCamera();
        cam.lookAtDirection(Vector3f.UNIT_Z, Vector3f.UNIT_Y);
        cam.setPerspective(60f, 1f, .1f, 100f);
        cam.setLocation(0f, 0f, -5f);

        viewPort = new ViewPort(cam, scene, new ViewPortArea(1, 1));
        viewPort.getLoadStorePolicy().setDepthStore(GpuImage.Store.DontCare);
        viewPort.setBackgroundColor(ColorRGBA.Black);

        runner.addApp(new FlyCamAppState(cam, inputManager));

        appInit(runner);

    }

    @Override
    public void update(AppRunner runner) {
        scheduler.runFrame(runner);
        ResourceLifecycle.flush();
    }

    @Override
    public void requestClose(AppRunner runner) {
        runner.stop(false);
    }

    @Override
    public void destroy(AppRunner runner) {
        Commands.setTemporaryPools(null);
        if (engine != null) {
            engine.destroy();
        }
        // completes once the window destroys its surface, which depends on the instance
        if (instance != null) {
            instance.destroy();
        }
        ResourceLifecycle.close();
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {
        logger.log(Level.SEVERE, "Unhandled exception thrown in " + thread, error);
        runner.stop(false);
    }

    /**
     * Returns the Vulkan instance.
     *
     * @return Vulkan instance, or null before the application is started
     */
    public VulkanInstance getInstance() {
        return instance;
    }

    /**
     * Returns the engine.
     *
     * @return engine, or null before the application is started
     */
    public VulkanEngine getEngine() {
        return engine;
    }

    /**
     * Returns the window.
     *
     * @return window, or null before the application is started
     */
    public SdlVulkanWindow getWindow() {
        return window;
    }

    private RenderTarget createDepthTarget(int width, int height) {
        GpuImage image = engine.createImage(new ImageInfo(GpuImage.Type.TwoDimensional)
                .setSize(width, height, 1)
                .setFormat(depthFormat)
                .setTiling(GpuImage.Tiling.Optimal)
                .setRoles(GpuImage.Role.DepthStencilAttachment));
        return RenderTarget.depth(engine.createImageView(image, ImageView.Type.TwoDimensional, GpuImage.Aspect.Depth));
    }

    private class Frame implements LogicalFrame {

        private final CommandBuffer cmd = graphicsPool.allocate(CommandBuffer.Level.Primary);
        private final FrameBuffer fbo = new FrameBuffer(1);

        private final Fence frameInFlight = engine.createFence(true);
        private final Semaphore imageAcquired = engine.createSemaphore();

        private Frame() {
            fbo.setColorTarget(0, RenderTarget.color(null));
        }

        @Override
        public void run(Engine engine, AppRunner runner) {
            if (!presenter.isAvailable()) {
                return;
            }
            frameInFlight.block(TimeUnit.SECONDS.toMillis(5));
            Optional<PresentTarget> acquired = presenter.acquireNextImage(imageAcquired, TimeUnit.SECONDS.toMillis(2));
            if (acquired.isEmpty()) {
                return;
            }
            frameInFlight.reset();
            appUpdate(runner);
            viewPort.getScene().updateControls(runner.getTimer().getTimePerFrame());
            PresentTarget target = acquired.get();
            fbo.getColorTarget(0).setView(target.getView());
            updateDepthTarget();
            updateViewport();
            GpuImage present = target.getView().getImage();
            cmd.reset();
            cmd.beginRecording();
            try (Commands.Session s = Commands.start(cmd)) {
                // the viewport begins and ends rendering to the frame buffer
                viewPort.setOutputFrameBuffer(fbo);
                appRender(cmd);
                present.transitionLayout(cmd, GpuImage.Layout.PresentSrc);
                cmd.await(imageAcquired, PipelineStage.ColorAttachmentOutput);
                // one semaphore per swapchain image: the presentation engine may still be
                // waiting on a semaphore of an earlier frame using a different image
                cmd.signal(target.getRenderCompleteSync());
            }
            cmd.endRecording();
            cmd.submit(frameInFlight);
            presenter.present(target);
        }

        /**
         * Replaces the depth target if it does not match the size of the acquired image. Called
         * after the frame-in-flight fence is waited on, so the old target is no longer in use.
         */
        private void updateDepthTarget() {
            RenderTarget depth = fbo.getDepthStencilTarget();
            RenderTarget color = fbo.getColorTarget(0);
            if (depth != null && depth.getWidth() == color.getWidth() && depth.getHeight() == color.getHeight()) {
                return;
            }
            if (depth != null) {
                depth.getImage().destroy(); // also destroys the view
            }
            fbo.setDepthStencilTarget(createDepthTarget(color.getWidth(), color.getHeight()));
        }

        /**
         * Sizes the viewport and the camera's aspect ratio to the acquired image, which is in
         * pixels and follows window resizes.
         */
        private void updateViewport() {
            RenderTarget color = fbo.getColorTarget(0);
            int width = color.getWidth(), height = color.getHeight();
            ViewPortArea area = viewPort.getArea();
            if (area.getWidth() != width || area.getHeight() != height) {
                area.setSize(width, height);
                cam.setAspectRatio((float) width / height);
            }
        }

    }

}
