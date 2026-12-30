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
import com.jme3.material.pbr.PBRTechnique;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.mesh.Mesh;
import com.jme3.mesh.shape.Box;
import com.jme3.mesh.shape.Sphere;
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

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Demo of the PBR technique: draws thousands of randomly placed and colored boxes and spheres with
 * random metallic and roughness values, lit by a directional, an ambient and a moving point light,
 * with a fly camera.
 *
 * <p>Note: I removed OpenGL fallback to make it simpler, so this technically shouldn't be in
 * jme3-agnostic anymore.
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
    private float time = 0f;

    private PerspectiveCamera cam;
    private ViewPort viewport;

    /**
     * Starts the demo.
     *
     * @param args {@code --gl} to draw with OpenGL instead of Vulkan
     */
    public static void main(String[] args) {
        // initialize the instance (empty if vulkan is unsupported)
        Optional<VulkanInstance> instance = VulkanInstance.build(VulkanInstance.Version.v13, b -> {
            b.addSdlExtensions();
            b.addDebugExtension();
            b.addLunarGLayer();
        });
        // throw if unsupported and add logger that logs all messages
        instance.orElseThrow(() -> new RuntimeException("Vulkan 1.3 not supported."))
                .createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);
        Window window = new SdlVulkanWindow(instance.get());
        Jme4PBR demo = new Jme4PBR(instance.get(), window);
        // start update loop with window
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

        // add inputManager to update loop (like stateManager)
        runner.addApp(inputManager);

        // create the engine instance to interface with vulkan
        engine = new VulkanEngine(instance, assetManager);

        // find a depth format to use in rendering
        depthFormat = engine.findSupportedFormat(GpuImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt).orElseThrow();

        // create a pools to spawn CommandBuffers with
        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        // image loaders transfer the images they load to the device with this pool
        loadingPool = engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer));

        // Commands handles isolated one-off CommandBuffer needs
        Commands.setTemporaryPools(() -> engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer)));

        // setup frames-in-flight (frame scheduler) and presentation to the screen (vulkan swapchain)
        scheduler = new FrameScheduler(engine, 3);
        presenter = engine.createPresenter(scheduler, window);
        scheduler.add(i -> new Frame()); // register LogicalFrame to act as individual frames-in-flight

        // create the main 3D scene
        Scene scene = new Scene();

        // add global lights to the scene
        scene.createDirectionalLight()
                .setDirection(new Vector3f(0.4f, -0.6f, 1f))
                .setColor(new ColorRGBA(2.5f, 2.4f, 2.2f, 1f));
        scene.createAmbientLight().setColor(new ColorRGBA(0.15f, 0.15f, 0.2f, 1f));
        pointLight = scene.createPointLight()
                .setColor(new ColorRGBA(30f, 12f, 4f, 1f))
                .setRadius(20f);

        // register techniques with the scene that can be used to render nodes later
        scene.getOrCreateTechnique(PBRTechnique.class, s -> new PBRTechnique(s, engine, scheduler.getCycle(), 32));
        scene.getOrCreateTechnique(UnshadedTechnique.class, s -> new UnshadedTechnique(s, engine, scheduler.getCycle(), 20 * 20 * 20));

        // load the "missing texture" image and create a texture from it
        GpuImage image = assetManager.loadImmutable(new ImageKey("Common/Textures/MissingTexture.png", true));
        texture = new ImageTexture(engine.createImageView(image), engine.createSampler(new SamplerInfo()
                .setMagFilter(FilterMode.Linear)
                .setMinFilter(FilterMode.Linear)));

        // distribute geometries (nodes with meshes attached) randomly
        Mesh sphereMesh = new Sphere(engine, 32, 32, 1f);
        Mesh boxMesh = new Box(engine, 1f, 1f, 1f);
        for (int i = 0; i < 38_000; i++) {

            // create and make visible (as a root node)
            Node n = scene.createNode();
            n.makeRoot();

            // set transform
            n.setTranslation(FastMath.rand.nextFloat() * 400, FastMath.rand.nextFloat() * 400, FastMath.rand.nextFloat() * 400);
            n.setRotation(new Quaternion().fromAngleAxis(FastMath.rand.nextFloat() * FastMath.TWO_PI, FastMath.randomUnitVector()));
            n.setScale(FastMath.rand.nextFloat() * 2f + 0.5f, FastMath.rand.nextFloat() * 2f + 0.5f, FastMath.rand.nextFloat() * 2f + 0.5f);

            // assign mesh to make it renderable
            n.setMesh(FastMath.rand.nextBoolean() ? boxMesh : sphereMesh);

            // indicate the techniques the node can be rendered with (PBR is preferred in the render step)
            n.setTag(UnshadedTechnique.TAG);
            n.setTag(PBRTechnique.TAG);

            // assign material parameters
            n.set(BaseColor.class, ColorRGBA.randomColor());
            n.set(Metallic.class, FastMath.rand.nextFloat());
            n.set(Roughness.class, FastMath.rand.nextFloat());
            if (FastMath.rand.nextBoolean()) {
                n.set(ColorMap.class, texture);
            }

            // assign custom data to the node
            n.set(RotationAxis.class, FastMath.randomUnitVector());
        }

        // create the camera
        cam = new PerspectiveCamera();
        cam.lookAtDirection(Vector3f.UNIT_Z, Vector3f.UNIT_Y);
        cam.setPerspective(90f, window.getAspectRatio(), 0.5f, 600);

        // create the viewport to render through
        viewport = new ViewPort(cam, scene, window.createArea());
        viewport.getLoadStorePolicy().setDepthStore(GpuImage.Store.DontCare);
        viewport.setBackgroundColor(ColorRGBA.Black);

        // create and add flyCam to control to camera
        FlyCamAppState flyCam = new FlyCamAppState(cam, inputManager);
        flyCam.getCamera().setMoveSpeed(20f);
        runner.addApp(flyCam);

    }

    @Override
    public void update(AppRunner runner) {
        scheduler.runFrame(runner); // run the next frame-in-flight
        ResourceLifecycle.flush(); // flush unreachable resources found by GC
    }

    @Override
    public void requestClose(AppRunner runner) {
        runner.stop(false); // stop update loop and exit on a requested close
    }

    @Override
    public void destroy(AppRunner runner) {
        logger.info("Closing application!");
        if (engine != null) {
            engine.destroy();
        }
        // completes once the window destroys its surface, which depends on the instance
        if (instance != null) {
            instance.destroy();
        }
        ResourceLifecycle.close(); // forcibly destroy remaining resources
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {
        // handle errors that reach the runner
        logger.log(Level.SEVERE, "Uncaught exception thrown in " + thread, error);
        runner.stop(false);
    }

    private void gameUpdate(float tpf) {

        // rotate each node around its RotationAxis, if present
        Scene s = viewport.getScene();
        Quaternion q = new Quaternion();
        for (int n : s.hierarchyOrdered()) {
            Vector3f axis = s.getProperty(RotationAxis.class, n, null);
            if (axis != null) {
                s.rotate(n, q.fromAngleNormalAxis(FastMath.PI * 0.5f * tpf, axis));
            }
        }

        // animate point light
        time += tpf;
        Vector3f position = new Vector3f(5f + 3.5f * FastMath.cos(time * 0.7f), 5f + 3.5f * FastMath.sin(time * 1.1f), -2.5f);
        pointLight.setPosition(position);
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

        // command buffer is reused by this frame
        private final CommandBuffer cmd = graphicsPool.allocate(CommandBuffer.Level.Primary);
        private final FrameBuffer fbo = new FrameBuffer(1);

        // synchronization objects
        private final Fence frameInFlight = engine.createFence(true);
        private final Semaphore imageAcquired = engine.createSemaphore();

        private Frame() {
            fbo.setColorTarget(0, RenderTarget.color(null));
        }

        @Override
        public void run(Engine engine, AppRunner runner) {
            if (!presenter.isAvailable()) {
                return; // cannot present: skip this update
            }

            // block until GPU commands previously submitted by this frame have completed
            frameInFlight.block(TimeUnit.SECONDS.toMillis(5));

            // acquire the next color image to render to
            Optional<PresentTarget> acquired = presenter.acquireNextImage(imageAcquired, TimeUnit.SECONDS.toMillis(2));
            if (acquired.isEmpty()) {
                return; // no image available: skip this update
            }

            // reset fence
            frameInFlight.reset();

            // run game update callback
            gameUpdate(runner.tpf());

            // assign presentation color target to the framebuffer
            PresentTarget target = acquired.get();
            fbo.getColorTarget(0).setView(target.getView());

            // ensure the depth target matches the color target's size
            updateDepthTarget();

            // update viewport area size to the color target's size
            updateViewport();

            // start submitting commands to the GPU through cmd
            cmd.reset();
            cmd.beginRecording();

            // make miscellaneous, isolation Command calls use cmd for submitting GPU commands
            try (Commands.Session s = Commands.start(cmd)) {

                // the viewport begins and ends rendering to the frame buffer
                viewport.setOutputFrameBuffer(fbo);

                // render the viewport. PBR is preferred over unshaded.
                viewport.render(cmd, PBRTechnique.class, UnshadedTechnique.class);

                // transition the color target to be presented to the screen
                target.getView().getImage().transitionLayout(cmd, GpuImage.Layout.PresentSrc);

                // await the color target to be fully acquired before running commands
                cmd.await(imageAcquired, PipelineStage.ColorAttachmentOutput);

                // signal that rendering is complete when commands finish
                cmd.signal(target.getRenderCompleteSync());
            }

            // end and submit cmd to the GPU for executing
            cmd.endRecording();
            cmd.submit(frameInFlight);

            // present the color target to the screen (synchronized by target.getRenderCompleteSync())
            presenter.present(target);
        }

        /**
         * Replaces the depth target if it does not match the size of the
         * acquired image. Called after the frame-in-flight fence is waited
         * on, so the old target is no longer in use.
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
            ViewPortArea area = viewport.getArea();
            if (area.getWidth() != width || area.getHeight() != height) {
                area.setSize(width, height);
                cam.setAspectRatio(window.getAspectRatio());
            }
        }

    }

    /**
     * Scene property to store the rotation axis of nodes.
     */
    private static class RotationAxis extends ObjectProperty<Vector3f> {
        public RotationAxis(Scene scene) {
            super(scene);
        }
    }

}
