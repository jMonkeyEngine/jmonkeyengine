package com.jme3.opengl;

import com.jme3.backend.FrameScheduler;
import com.jme3.backend.PresentTarget;
import com.jme3.backend.Presenter;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.util.Flag;
import com.jme3.window.GlWindow;

import java.util.Optional;

import static org.lwjgl.opengl.GL30.*;

/**
 * Presents frames of an OpenGL engine to a {@link GlWindow}. Frames are drawn to images of the
 * presenter, as they would be to swapchain images in Vulkan, and {@link #present presenting}
 * copies the image to the window's default framebuffer, flipped from Vulkan's top-down row order
 * to OpenGL's bottom-up order, and swaps buffers.
 */
public class GlPresenter implements Presenter {

    private static final int IMAGES = 3;

    private final GlEngine engine;
    private final FrameScheduler scheduler;
    private final GlWindow window;
    private final Format format;
    private final Target[] targets = new Target[IMAGES];
    private int width, height, next = 0;

    private final class Target implements PresentTarget {

        final EngineImage image;
        final ImageView view;
        final GlBinarySemaphore renderComplete;

        Target(int w, int h) {
            image = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                    .setSize(w, h, 1)
                    .setFormat(format)
                    .setTiling(EngineImage.Tiling.Optimal)
                    .setRoles(Flag.of(EngineImage.Role.ColorAttachment, EngineImage.Role.TransferSrc)));
            view = engine.createImageView(image);
            renderComplete = new GlBinarySemaphore(engine);
        }

        void destroy() {
            view.destroy();
            image.destroy();
            renderComplete.destroy();
        }

        @Override
        public ImageView getView() {
            return view;
        }

        @Override
        public Semaphore getRenderCompleteSync() {
            return renderComplete;
        }

    }

    GlPresenter(GlEngine engine, FrameScheduler scheduler, GlWindow window) {
        this.engine = engine;
        this.scheduler = scheduler;
        this.window = window;
        this.format = engine.getCaps().framebufferSrgb ? Format.BGRA8_SRGB : Format.RGBA8_UNorm;
    }

    @Override
    public boolean isAvailable() {
        return window.getContext() != 0L && window.getFramebufferWidth() > 0 && window.getFramebufferHeight() > 0;
    }

    @Override
    public Optional<PresentTarget> acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis) {
        if (!isAvailable()) {
            return Optional.empty();
        }
        engine.checkGlThread();
        int w = window.getFramebufferWidth(), h = window.getFramebufferHeight();
        if (w != width || h != height) {
            // commands issued for the old images are ordered before their deletion by OpenGL
            destroyTargets();
            width = w;
            height = h;
        }
        Target t = targets[next];
        if (t == null) {
            t = targets[next] = new Target(w, h);
        }
        next = (next + 1) % targets.length;
        // the image is available at once: OpenGL orders its last presentation before any use
        if (fence instanceof GlFence) {
            ((GlFence)fence).signalNow();
        }
        return Optional.of(t);
    }

    @Override
    public void present(PresentTarget target, Semaphore... waits) {
        engine.checkGlThread();
        engine.runPendingTasks();
        GlState state = engine.getState();
        GlFramebuffers.Tex src = engine.getFramebuffers().resolve(target.getView().getImage());
        engine.getFramebuffers().scratch(true, GL_COLOR_ATTACHMENT0, src);
        state.bindDrawFramebuffer(0);
        glDrawBuffer(GL_BACK);
        state.enable(GL_SCISSOR_TEST, false);
        boolean srgb = engine.getCaps().framebufferSrgb;
        if (srgb) {
            // copies the encoded values as they are, whether or not the window is sRGB capable
            state.enable(GL_FRAMEBUFFER_SRGB, false);
        }
        int w = target.getView().getImage().getSize().x, h = target.getView().getImage().getSize().y;
        glBlitFramebuffer(0, 0, w, h, 0, h, w, 0, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        if (srgb) {
            state.enable(GL_FRAMEBUFFER_SRGB, true);
        }
        engine.checkError("presenting");
        window.swapBuffers();
    }

    private void destroyTargets() {
        for (int i = 0; i < targets.length; i++) {
            if (targets[i] != null) {
                targets[i].destroy();
                targets[i] = null;
            }
        }
    }

    @Override
    public void destroy() {
        destroyTargets();
    }

    public FrameScheduler getScheduler() {
        return scheduler;
    }

}
