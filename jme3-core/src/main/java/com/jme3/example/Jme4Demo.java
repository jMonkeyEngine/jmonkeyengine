package com.jme3.example;

import com.jme3.app.FlyCamAppState;
import com.jme3.asset.AssetManager;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.asset.plugins.ClasspathLocator;
import com.jme3.backend.*;
import com.jme3.input.InputManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.renderer.camera.PerspectiveCamera;
import com.jme3.scene.Mesh;
import com.jme3.scene.shape.Box;
import com.jme3.texture.ImageTexture;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.VulkanLogger;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.VulkanImageLoader;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.images.newimage.SamplerInfo;
import com.jme3.vulkan.material.experimental.UnshadedTechnique;
import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.BaseColor;
import com.jme3.vulkan.scene.properties.ColorMap;
import com.jme3.vulkan.scene.properties.ObjectProperty;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.util.Flag;
import com.jme3.window.*;
import com.jme3.window.Window;

import java.awt.*;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Jme4Demo implements App {

    private static final Logger logger = Logger.getLogger(Jme4Demo.class.getName());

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
    private Sampler sampler;
    private ImageTexture texture;

    private PerspectiveCamera cam;
    private ViewPort viewport;

    public static void main(String[] args) {
        VulkanInstance instance = VulkanInstance.build(VulkanInstance.Version.v13, b -> {
            b.addSdlExtensions();
            b.addDebugExtension();
            b.addLunarGLayer();
        });
        instance.createLogger(VulkanLogger.Severity.All, VulkanLogger.Type.All);
        Window window = new SdlVulkanWindow(instance);
        Jme4Demo demo = new Jme4Demo(instance, window);
        AppRunner runner = new WindowedAppRunner(window, demo);
        runner.start(false);
    }

    public Jme4Demo(VulkanInstance instance, Window window) {
        this.instance = instance;
        this.window = window;
        this.inputManager = new InputManager(window.getMouseInput(), window.getKeyInput(), window.getJoyInput(), window.getTouchInput());
        assetManager.registerLocator(ClasspathLocator::new);
    }

    @Override
    public void initialize(AppRunner runner) {

        engine = new SimpleVulkanEngine(instance);
        graphicsPool = engine.createCommandPool(Engine.Queue.Graphics, CommandPool.Create.ResetCommandBuffer);
        // image loaders transfer the images they load to the device with this pool
        loadingPool = engine.createCommandPool(Engine.Queue.Graphics,
                Flag.of(CommandPool.Create.Transient, CommandPool.Create.ResetCommandBuffer));
        assetManager.registerLoader(() -> new VulkanImageLoader(engine, loadingPool), "png", "jpg", "jpeg");
        depthFormat = engine.findSupportedFormat(EngineImage.Tiling.Optimal, FormatFeature.DepthStencilAttachment,
                Format.Depth32_SFloat, Format.Depth32_SFloat_Stencil8_UInt, Format.Depth24_UNorm_Stencil8_UInt).orElseThrow();
        scheduler = new FrameScheduler(engine, 3);
        presenter = engine.createPresenter(scheduler, window);
        scheduler.add(i -> new Frame());

        Scene scene = new Scene();
        scene.getOrCreateTechnique(UnshadedTechnique.class, s -> new UnshadedTechnique(s, engine, scheduler.getCycle(), 4));

        // loaded to the device by the image loader, and shared by every box; flipped, since the
        // box's texture coordinates put v = 0 at the bottom of the image. Loaded as a mutable
        // asset, so the image is the demo's own, and the texture may own and destroy it.
        EngineImage image = assetManager.loadMutable(
                new VulkanImageLoader.ImageKey("Common/Textures/MissingTexture.png", true), false);
        sampler = engine.createSampler(new SamplerInfo());
        texture = new ImageTexture(engine.createImageView(image), sampler);

        Mesh mesh = new Box(engine, 1f, 1f, 1f);
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                Node box = scene.createNode();
                box.makeRoot();
                box.setTranslation(i * 4, j * 4, 0);
                box.setMesh(mesh);
                box.setTag(UnshadedTechnique.TAG);
                box.set(BaseColor.class, ColorRGBA.randomColor());
                box.set(ColorMap.class, texture);
                box.set(RotationAxis.class, FastMath.randomUnitVector());
            }
        }

        cam = new PerspectiveCamera();
        cam.setLocation(0f, 0f, -5f);
        cam.lookAtDirection(Vector3f.UNIT_Z, Vector3f.UNIT_Y);
        // sized to each acquired image when rendering, which can differ from the window size
        viewport = new ViewPort(cam, scene, new ViewPortArea(1, 1));
        viewport.getLoadStorePolicy().setDepthStore(EngineImage.Store.DontCare);
        viewport.setBackgroundColor(new ColorRGBA(0.2f, 0.2f, 0.25f, 1f));

        runner.addApp(new FlyCamAppState(cam, inputManager));

    }

    @Override
    public void update(AppRunner runner) {
        float tpf = runner.getTimer().getTimePerFrame();
        // dispatches the input events polled by the window to mappings such as the fly camera's
        inputManager.update(tpf);
        scheduler.runFrame(runner);
        ResourceLifecycle.flush();
    }

    @Override
    public void requestClose(AppRunner runner) {
        runner.stop(false);
    }

    @Override
    public void destroy(AppRunner runner) {
        if (engine != null) {
            engine.waitIdle();
            // the presenter's swapchain is destroyed before the device it was created on
            if (presenter != null) {
                presenter.destroy();
            }
            if (scheduler != null) {
                scheduler.destroy();
            }
            if (texture != null) {
                texture.destroy();
            }
            if (sampler != null) {
                sampler.destroy();
            }
            if (loadingPool != null) {
                loadingPool.destroy();
            }
            engine.destroy();
        }
        // completes once the window destroys its surface, which depends on the instance
        instance.destroy();
        ResourceLifecycle.flush();
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {
        logger.log(Level.SEVERE, "Error thrown in " + thread, error);
    }

    private void gameUpdate(float tpf) {
        Scene s = viewport.getScene();
        for (int n : s.hierarchyOrdered()) {
            s.rotate(n, new Quaternion().fromAngleAxis(FastMath.PI * 0.5f * tpf,
                    s.getProperty(RotationAxis.class, n, Vector3f.UNIT_Y)));
        }
    }

    /**
     * Creates a depth target for a frame to render with.
     *
     * @param width width of the target
     * @param height height of the target
     * @return new depth target, owned by the caller
     */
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
            gameUpdate(runner.getTimer().getTimePerFrame());
            PresentTarget target = acquired.get();
            fbo.getColorTargets().get(0).setView(target.getView());
            updateDepthTarget();
            updateViewport();
            EngineImage present = target.getView().getImage();
            cmd.reset();
            cmd.beginRecording();
            try (Commands.Session s = Commands.start(cmd)) {
                // the viewport begins and ends rendering to the frame buffer
                viewport.setOutputFrameBuffer(fbo);
                viewport.render(cmd, UnshadedTechnique.class);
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
                depth.getView().getImage().destroy(); // also destroys the view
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
                cam.setPerspective(90f, (float)width / height, 0.1f, 100f);
            }
        }

    }

    private static class RotationAxis extends ObjectProperty<Vector3f> {
        public RotationAxis(Scene scene) {
            super(scene);
        }
    }

}
