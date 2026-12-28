package com.jme3.agnostic;

import com.jme3.app.App;
import com.jme3.app.AppRunner;
import com.jme3.app.WindowedAppRunner;
import com.jme3.asset.AssetManager;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.backend.*;
import com.jme3.camera.FlyCamAppState;
import com.jme3.camera.PerspectiveCamera;
import com.jme3.camera.ViewPort;
import com.jme3.camera.ViewPortArea;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.commands.Commands;
import com.jme3.formats.Format;
import com.jme3.image.*;
import com.jme3.input.InputManager;
import com.jme3.light.Light;
import com.jme3.light.Lights;
import com.jme3.material.pbr.PBRTechnique;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.mesh.Mesh;
import com.jme3.mesh.shape.Box;
import com.jme3.mesh.shape.Sphere;
import com.jme3.opengl.GlEngine;
import com.jme3.opengl.GlWindow;
import com.jme3.opengl.SdlGlWindow;
import com.jme3.pipeline.PipelineStage;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.*;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.util.Flag;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanEngine;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.VulkanLogger;
import com.jme3.vulkan.window.SdlVulkanWindow;
import com.jme3.window.Window;

import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Demo of the PBR technique: draws thousands of randomly placed and colored boxes and spheres with
 * random metallic and roughness values, lit by a directional, an ambient and a moving point light,
 * with a fly camera.
 *
 * <p>Draws with Vulkan by default, or with OpenGL when run with {@code --gl}.
 */
public class Jme4PBR implements App {

    private static final Logger logger = Logger.getLogger(Jme4PBR.class.getName());

    private final VulkanInstance instance;
    private final Window window;
    private final InputManager inputManager;
    private final AssetManager assetManager = new DesktopAssetManager();

    private Engine engine;
    private FrameScheduler scheduler;
    private Presenter presenter;
    private CommandPool graphicsPool;
    private CommandPool loadingPool;
    private Format depthFormat;
    private Texture texture;
    private Light pointLight;
    private Node pointLightMarker;
    private float time = 0f;

    private PerspectiveCamera cam;
    private ViewPort viewport;

    /**
     * Starts the demo.
     *
     * @param args {@code --gl} to draw with OpenGL instead of Vulkan
     */
    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--gl")) {
            // OpenGL needs no instance: the engine is created for the window's context
            Window window = new SdlGlWindow();
            new WindowedAppRunner(window, new Jme4PBR(null, window)).start(false);
            return;
        }
        VulkanInstance instance = VulkanInstance.build(VulkanInstance.Version.v13, b -> {
            b.addSdlExtensions();
            b.addDebugExtension();
            b.addLunarGLayer();
        });
        instance.createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);
        Window window = new SdlVulkanWindow(instance);
        Jme4PBR demo = new Jme4PBR(instance, window);
        AppRunner runner = new WindowedAppRunner(window, demo);
        runner.start(false);
    }

    /**
     * Creates the demo.
     *
     * @param instance Vulkan instance to draw with, or null to draw with OpenGL
     * @param window window to draw to, made for the API chosen by {@code instance}
     */
    public Jme4PBR(VulkanInstance instance, Window window) {
        this.instance = instance;
        this.window = window;
        this.inputManager = new InputManager(window);
    }

    @Override
    public void initialize(AppRunner runner) {

        runner.addApp(inputManager);

        engine = instance != null ? new VulkanEngine(instance, assetManager)
                : GlEngine.create((GlWindow)window, assetManager);
        depthFormat = engine.findSupportedFormat(GpuImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt).orElseThrow();

        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        // image loaders transfer the images they load to the device with this pool
        loadingPool = engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer));
        // commands recorded outside a command session go to temporary buffers, from a pool per thread
        Commands.setTemporaryPools(() -> engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer)));

        scheduler = new FrameScheduler(engine, 3);
        presenter = engine.createPresenter(scheduler, window);
        scheduler.add(i -> new Frame());

        Scene scene = new Scene();
        // the PBR technique lights its nodes with the scene's lights, kept in a buffer of its own
        Lights lights = Lights.get(scene);
        lights.createDirectional()
                .setDirection(new Vector3f(0.4f, -0.6f, 1f))
                .setColor(new ColorRGBA(2.5f, 2.4f, 2.2f, 1f));
        lights.createAmbient().setColor(new ColorRGBA(0.15f, 0.15f, 0.2f, 1f));
        // point lights fall off with the square of distance, so they need to be bright
        pointLight = lights.createPoint()
                .setColor(new ColorRGBA(30f, 12f, 4f, 1f))
                .setRadius(20f);
        scene.getOrCreateTechnique(PBRTechnique.class, s -> new PBRTechnique(s, engine, scheduler.getCycle(), 32));
        scene.getOrCreateTechnique(UnshadedTechnique.class, s -> new UnshadedTechnique(s, engine, scheduler.getCycle(), 20 * 20 * 20));

        GpuImage image = assetManager.loadImmutable(new ImageKey("Common/Textures/MissingTexture.png", true));
        texture = new ImageTexture(engine.createImageView(image), engine.createSampler(new SamplerInfo()
                .setMagFilter(FilterMode.Linear)
                .setMinFilter(FilterMode.Linear)));

        // metallic increases to the right, roughness increases downward
        Mesh sphereMesh = new Sphere(engine, 32, 32, 1f);
        Mesh boxMesh = new Box(engine, 1f, 1f, 1f);
        int count = 35;
        float spacing = 1f;
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < count; j++) {
                for (int k = 0; k < count; k++) {
                    Node ball = scene.createNode();
                    ball.makeRoot();
                    ball.setTranslation(FastMath.rand.nextFloat() * 400, FastMath.rand.nextFloat() * 400, FastMath.rand.nextFloat() * 400);
                    ball.setRotation(new Quaternion().fromAngleAxis(FastMath.rand.nextFloat() * FastMath.TWO_PI, FastMath.randomUnitVector()));
                    ball.setScale(FastMath.rand.nextFloat() * 2f + 0.5f, FastMath.rand.nextFloat() * 2f + 0.5f, FastMath.rand.nextFloat() * 2f + 0.5f);
                    ball.setMesh(FastMath.rand.nextBoolean() ? boxMesh : sphereMesh);
                    ball.setTag(UnshadedTechnique.TAG);
                    ball.setTag(PBRTechnique.TAG);
                    ball.set(BaseColor.class, ColorRGBA.randomColor());
                    ball.set(Metallic.class, FastMath.rand.nextFloat());
                    ball.set(Roughness.class, FastMath.rand.nextFloat());
                    ball.set(RotationAxis.class, FastMath.randomUnitVector());
                    //ball.set(CullModeType.class, FastMath.rand.nextBoolean() ? CullMode.Back : CullMode.Front);
                    if (FastMath.rand.nextBoolean()) {
                        ball.set(ColorMap.class, texture);
                    }
                }
            }
        }

        // loaded to the device by the image loader; flipped, since the box's texture coordinates
        // put v = 0 at the bottom of the image.
        Node box = scene.createNode();
        box.makeRoot();
        box.setTranslation((count - 1) * spacing * 0.5f, -3.5f, 0f);
        box.setMesh(new Box(engine, 1f, 1f, 1f));
        box.setTag(PBRTechnique.TAG);
        box.set(ColorMap.class, texture);
        box.set(Metallic.class, 0f);
        box.set(Roughness.class, 0.4f);
        box.set(RotationAxis.class, FastMath.randomUnitVector());

        // marks the point light, glowing in its color
        pointLightMarker = scene.createNode();
        pointLightMarker.makeRoot();
        pointLightMarker.setMesh(new Sphere(engine, 12, 12, 0.25f));
        pointLightMarker.setTag(PBRTechnique.TAG);
        pointLightMarker.set(BaseColor.class, ColorRGBA.Black);
        pointLightMarker.set(Emissive.class, new ColorRGBA(1f, 0.4f, 0.13f, 1f));
        pointLightMarker.set(EmissivePower.class, 1f);
        pointLightMarker.set(EmissiveIntensity.class, 1f);

        cam = new PerspectiveCamera();
        float center = (count - 1) * spacing * 0.5f;
        //cam.setLocation(center, center - 1f, -50f);
        cam.lookAtDirection(Vector3f.UNIT_Z, Vector3f.UNIT_Y);
        cam.setFarDistance(100f);
        cam.setNearDistance(99f);
        // sized to each acquired image when rendering, which can differ from the window size
        viewport = new ViewPort(cam, scene, new ViewPortArea(1, 1));
        viewport.getLoadStorePolicy().setDepthStore(GpuImage.Store.DontCare);
        viewport.setBackgroundColor(ColorRGBA.Black);

        var flyCam = new FlyCamAppState(cam, inputManager);
        flyCam.getCamera().setMoveSpeed(20f);
        runner.addApp(flyCam);

    }

    @Override
    public void update(AppRunner runner) {
        float tpf = runner.getTimer().getTimePerFrame();
        scheduler.runFrame(runner);
        cam.setPerspective(90f, 1f, 1f, 1000f);
        ResourceLifecycle.flush();
        //System.out.println("FPS: " + runner.getTimer().getFrameRate());
    }

    @Override
    public void requestClose(AppRunner runner) {
        runner.stop(false);
    }

    @Override
    public void destroy(AppRunner runner) {
        logger.info("Closing application!");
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
        logger.log(Level.SEVERE, "Uncaught exception thrown in " + thread, error);
    }

    private void gameUpdate(float tpf) {
        Scene s = viewport.getScene();
        Quaternion q = new Quaternion();
        for (int n : s.hierarchyOrdered()) {
            Vector3f axis = s.getProperty(RotationAxis.class, n, null);
            if (axis != null) {
                s.rotate(n, q.fromAngleNormalAxis(FastMath.PI * 0.5f * tpf, axis));
            }
        }
        // the point light circles in front of the spheres
        time += tpf;
        Vector3f position = new Vector3f(5f + 3.5f * FastMath.cos(time * 0.7f), 5f + 3.5f * FastMath.sin(time * 1.1f), -2.5f);
        pointLight.setPosition(position);
        pointLightMarker.setTranslation(position);
    }

    /**
     * Creates a depth target for a frame to render with.
     *
     * @param width width of the target
     * @param height height of the target
     * @return new depth target, owned by the caller
     */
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
        private final FrameBuffer fbo = new FrameBuffer();

        private final Fence frameInFlight = engine.createFence(true);
        private final Semaphore imageAcquired = engine.createSemaphore();

        private Frame() {
            fbo.setColorTarget(, RenderTarget.color(null));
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
            gameUpdate(runner.getTimer().getTimePerFrame());
            PresentTarget target = acquired.get();
            fbo.getColorTargets().get(0).setView(target.getView());
            updateDepthTarget();
            updateViewport();
            GpuImage present = target.getView().getImage();
            cmd.reset();
            cmd.beginRecording();
            try (Commands.Session s = Commands.start(cmd)) {
                // the viewport begins and ends rendering to the frame buffer
                viewport.setOutputFrameBuffer(fbo);
                viewport.render(cmd, PBRTechnique.class);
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
            ViewPortArea area = viewport.getArea();
            if (area.getWidth() != width || area.getHeight() != height) {
                area.setSize(width, height);
                cam.setPerspective(60f, (float)width / height, 0.1f, 100f);
            }
        }

    }

    private static class RotationAxis extends ObjectProperty<Vector3f> {
        public RotationAxis(Scene scene) {
            super(scene);
        }
    }

}
