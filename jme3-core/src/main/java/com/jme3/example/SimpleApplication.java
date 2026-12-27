package com.jme3.example;

import com.jme3.app.App;
import com.jme3.app.AppRunner;
import com.jme3.app.WindowedAppRunner;
import com.jme3.camera.FlyCamAppState;
import com.jme3.asset.AssetManager;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.asset.plugins.ClasspathLocator;
import com.jme3.backend.*;
import com.jme3.input.InputManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.opengl.GlEngine;
import com.jme3.opengl.GlWindow;
import com.jme3.opengl.SdlGlWindow;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.camera.PerspectiveCamera;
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
import com.jme3.material.pbr.PBRTechnique;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.pipeline.PipelineStage;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.scene.Scene;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.util.Flag;
import com.jme3.vulkan.window.SdlVulkanWindow;
import com.jme3.window.Window;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base of simple applications: a window, an engine, a scene with the PBR and unshaded techniques,
 * and a fly camera. {@link #start(GraphicsAPI)} picks whether the engine draws with Vulkan or
 * OpenGL, and {@link #start()} uses Vulkan where the system supports it and OpenGL elsewhere;
 * everything else works the same with either.
 */
public abstract class SimpleApplication implements App {

    private static final Logger logger = Logger.getLogger(SimpleApplication.class.getName());

    protected Engine engine;
    protected ViewPort viewPort;
    protected PerspectiveCamera cam;
    protected Scene scene;
    protected InputManager inputManager;
    protected final AssetManager assetManager = new DesktopAssetManager();

    private GraphicsAPI api;
    private VulkanInstance instance; // null with OpenGL
    private Window window;
    private FrameScheduler scheduler;
    private Presenter presenter;
    private CommandPool graphicsPool;
    private Format depthFormat;

    /**
     * Starts the application, drawing with Vulkan if the system has a Vulkan instance and a
     * device with everything the Vulkan engine requires, such as dynamic rendering, and with
     * OpenGL otherwise. Must be called on the main thread.
     *
     * @throws IllegalStateException if already started
     */
    public void start() {
        start(null);
    }

    /**
     * Starts the application, drawing with {@code api}. Must be called on the main thread.
     *
     * @param api graphics API to draw with, or null to choose as {@link #start()} does
     * @throws IllegalStateException if already started
     * @throws UnsupportedOperationException if Vulkan is asked for and the system does not
     *                                       support the Vulkan engine
     */
    public void start(GraphicsAPI api) {
        if (this.api != null) {
            throw new IllegalStateException("Application already started.");
        }
        if (api != GraphicsAPI.OpenGL) {
            // created before the window, whose type depends on whether Vulkan is supported
            engine = createVulkanEngine();
            if (engine != null) {
                api = GraphicsAPI.Vulkan;
            } else if (api == GraphicsAPI.Vulkan) {
                throw new UnsupportedOperationException("The system does not support the Vulkan engine; see the log for why.");
            } else {
                logger.info("Vulkan is not supported; drawing with OpenGL.");
                api = GraphicsAPI.OpenGL;
            }
        }
        this.api = api;
        // the OpenGL engine is created in initialize, for the context of the window then created
        window = api == GraphicsAPI.Vulkan ? new SdlVulkanWindow(instance) : new SdlGlWindow();
        AppRunner runner = new WindowedAppRunner(window, this);
        runner.start(false);
    }

    /**
     * Creates the Vulkan instance and engine, if the system supports them.
     *
     * @return the engine, or null if there is no Vulkan instance or the engine is not
     * {@link Engine#isSupported() supported}, in which case nothing is left created
     */
    private Engine createVulkanEngine() {
        try {
            instance = VulkanInstance.build(VulkanInstance.Version.v13, b -> {
                b.addSdlExtensions();
                b.addDebugExtension();
                b.addLunarGLayer();
            });
        } catch (RuntimeException | LinkageError e) {
            // no Vulkan loader or driver, or no instance with the extensions needed
            logger.log(Level.INFO, "Failed to create a Vulkan instance.", e);
            instance = null;
            return null;
        }
        instance.createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);
        Engine e = new SimpleVulkanEngine(instance, assetManager);
        if (e.isSupported()) {
            return e;
        }
        e.destroy();
        instance.destroy();
        instance = null;
        return null;
    }

    /**
     * @return graphics API the application draws with, or null before it is started
     */
    public GraphicsAPI getGraphicsAPI() {
        return api;
    }

    @Override
    public void initialize(AppRunner runner) {

        assetManager.registerLocator(ClasspathLocator::new);
        inputManager = new InputManager(window);
        runner.addApp(inputManager);

        // the engine also registers the image and model loaders with the asset manager; the
        // Vulkan engine already exists, since start needed to know whether it is supported
        if (api == GraphicsAPI.OpenGL) {
            engine = GlEngine.create((GlWindow)window, assetManager);
        }
        if (!engine.isSupported()) {
            throw new UnsupportedOperationException("The system does not support the " + api + " engine.");
        }
        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        // commands recorded outside a command session go to temporary buffers, from a pool per thread
        Commands.setTemporaryPools(() -> engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer)));
        depthFormat = engine.findSupportedFormat(EngineImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt).orElseThrow();
        scheduler = new FrameScheduler(engine, 3);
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
        viewPort.getLoadStorePolicy().setDepthStore(EngineImage.Store.DontCare);
        viewPort.setBackgroundColor(ColorRGBA.Black);

        runner.addApp(new FlyCamAppState(cam, inputManager));

        simpleInit(runner);

    }

    @Override
    public void update(AppRunner runner) {
        //inputManager.update(runner.getTimer().getTimePerFrame());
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
        if (engine != null) engine.destroy();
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

    protected abstract void simpleInit(AppRunner runner);

    protected abstract void simpleUpdate(AppRunner runner);

    protected void simpleRender(CommandBuffer cmd) {
        viewPort.render(cmd, PBRTechnique.class, UnshadedTechnique.class);
    }

    private RenderTarget createDepthTarget(int width, int height) {
        EngineImage image = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setSize(width, height, 1)
                .setFormat(depthFormat)
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(EngineImage.Role.DepthStencilAttachment));
        return RenderTarget.createDepthTarget(engine.createImageView(image, ImageView.Type.TwoDimensional, EngineImage.Aspect.Depth));
    }

    private class Frame implements LogicalFrame {

        private final CommandBuffer cmd = graphicsPool.allocate(CommandBuffer.Level.Primary);
        private final FrameBuffer fbo = new FrameBuffer();

        private final Fence frameInFlight = engine.createFence(true);
        private final Semaphore imageAcquired = engine.createSemaphore();

        private Frame() {
            fbo.addColorTarget(RenderTarget.createColorTarget(null));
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
            simpleUpdate(runner);
            viewPort.getScene().updateControls(runner.getTimer().getTimePerFrame());
            PresentTarget target = acquired.get();
            fbo.getColorTargets().get(0).setView(target.getView());
            updateDepthTarget();
            updateViewport();
            EngineImage present = target.getView().getImage();
            cmd.reset();
            cmd.beginRecording();
            try (Commands.Session s = Commands.start(cmd)) {
                // the viewport begins and ends rendering to the frame buffer
                viewPort.setOutputFrameBuffer(fbo);
                simpleRender(cmd);
                present.transitionLayout(cmd, EngineImage.Layout.PresentSrc);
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
         * Replaces the depth target if it does not match the size of the
         * acquired image. Called after the frame-in-flight fence is waited
         * on, so the old target is no longer in use.
         */
        private void updateDepthTarget() {
            RenderTarget depth = fbo.getDepthStencilTarget();
            RenderTarget color = fbo.getColorTargets().get(0);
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
            RenderTarget color = fbo.getColorTargets().get(0);
            int width = color.getWidth(), height = color.getHeight();
            ViewPortArea area = viewPort.getArea();
            if (area.getWidth() != width || area.getHeight() != height) {
                area.setSize(width, height);
                cam.setAspectRatio((float)width / height);
            }
        }

    }

}
