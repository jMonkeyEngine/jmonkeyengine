/*
 * Copyright (c) 2025-2026, jMonkeyEngine
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * 3. Neither the name of the copyright holder nor the names of its
 *    contributors may be used to endorse or promote products derived from
 *    this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.web.context;

import com.jme3.asset.AssetManager;
import com.jme3.input.JoyInput;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.TouchInput;
import com.jme3.material.Material;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.opengl.GLRenderer;
import com.jme3.scene.Geometry;
import com.jme3.system.AppSettings;
import com.jme3.system.DisplayScaleUtils;
import com.jme3.system.Displays;
import com.jme3.system.JmeContext;
import com.jme3.system.JmeVersion;
import com.jme3.system.NanoTimer;
import com.jme3.system.SystemListener;
import com.jme3.system.Timer;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.FrameBuffer.FrameBufferTarget;
import com.jme3.texture.Image;
import com.jme3.texture.Image.Format;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.ui.Picture;
import com.jme3.web.WebBinds;
import com.jme3.web.WebBindsAsync;
import com.jme3.web.input.WebJoyInput;
import com.jme3.web.input.WebKeyInput;
import com.jme3.web.input.WebMouseInput;
import com.jme3.web.input.WebTouchInput;
import com.jme3.web.rendering.WebGL;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/**
 * Runs the application on a WebGL2 canvas and schedules frames with the browser.
 */
public final class WebContext implements JmeContext {
    private static final Logger logger = Logger.getLogger(WebContext.class.getName());
    private static final String THREAD_NAME = "jME3 Web Main";
    private static final int STOP_FRAMES = -2;
    private static final int WAIT_FOR_REFRESH = -1;

    private static volatile WebContext activeContext;

    private final AtomicBoolean created = new AtomicBoolean(false);
    private final AtomicBoolean restartRequested = new AtomicBoolean(false);
    private final AtomicBoolean started = new AtomicBoolean();

    private final AppSettings settings = new AppSettings(true);
    private Timer timer;
    private SystemListener listener;
    private Renderer renderer;
    private WebGL webGL;
    private WebJoyInput joyInput;
    private WebTouchInput touchInput;
    private HTMLCanvasElement canvasTarget;
    private RenderManager renderManager;
    private AssetManager assetManager;

    private Material blitMat;
    private Geometry blitGeom;

    private FrameBuffer auxiliaryFrameBuffer;
    private boolean auxiliaryFrameBufferRefreshed = false;
    private boolean needAuxiliaryFrameBuffer = false;

    private long timeThen;
    private long pingDelta = -1;

    private int canvasWidth;
    private int canvasHeight;
    private float canvasPixelRatio = 1f;
    private int logicalTargetW;
    private int logicalTargetH;
    private int framebufferTargetW;
    private int framebufferTargetH;
    private int internalTargetW;
    private int internalTargetH;

    WebContext() {
    }

    /**
     * Receives canvas dimensions and the device pixel ratio from the browser.
     */
    @JSFunctor
    public interface CanvasResizeHandler extends JSObject {
        void onResize(int width, int height, float pixelRatio);
    }

    @Override
    public Type getType() {
        return Type.Display;
    }

    /**
     * Accesses the listener that receives events related to this context.
     *
     * @return the pre-existing instance
     */
    @Override
    public SystemListener getSystemListener() {
        return listener;
    }

    @Override
    public void setSystemListener(SystemListener listener) {
        this.listener = listener;
    }

    private void rebuildAuxiliaryFrameBufferIfNeeded(int width, int height) {
        // This attachment is sampled by the blit pass. Copied application
        // settings may request canvas antialiasing, but not multisample textures.
        int samples = 1;
        boolean srgb = settings.isGammaCorrection();

        if (auxiliaryFrameBuffer != null && auxiliaryFrameBuffer.getWidth() == width
                && auxiliaryFrameBuffer.getHeight() == height) {
            return;
        }

        logger.info("Rebuild auxiliary framebuffer: " + width + "x" + height + " srgb=" + srgb + " samples="
                + samples);

        // Preserve precision before sRGB conversion where float attachments are renderable.
        Format color = srgb && renderer.getCaps().contains(com.jme3.renderer.Caps.HalfFloatColorBufferRGBA)
                ? Format.RGBA16F
                : Format.RGBA8;
        Texture2D colorTex = new Texture2D(new Image(color, width, height, null, ColorSpace.Linear));
        colorTex.setMagFilter(com.jme3.texture.Texture.MagFilter.Bilinear);
        colorTex.setMinFilter(com.jme3.texture.Texture.MinFilter.BilinearNoMipMaps);
        FrameBuffer mainFrameBuffer = new FrameBuffer(width, height, samples);
        mainFrameBuffer.addColorTarget(FrameBufferTarget.newTarget(colorTex));

        boolean hasDepth = settings.getDepthBits() > 0;
        boolean hasStencil = settings.getStencilBits() > 0;
        if (hasDepth || hasStencil) {
            if (hasStencil) {
                mainFrameBuffer.setDepthTarget(FrameBufferTarget.newTarget(Format.Depth24Stencil8));
            } else {
                mainFrameBuffer.setDepthTarget(FrameBufferTarget.newTarget(Format.Depth));
            }
        }

        if (this.auxiliaryFrameBuffer != null) {
            this.auxiliaryFrameBuffer.dispose();
        }

        this.auxiliaryFrameBuffer = mainFrameBuffer;
        auxiliaryFrameBufferRefreshed = true;
    }

    /**
     * Query the sample counts supported by one linear renderbuffer format on the
     * render thread after initialization. All attachments must support the same
     * count. The global framebuffer limit alone cannot guarantee this.
     *
     * @param format the color or depth attachment format
     * @return the reported counts, or an empty array when unavailable
     */
    public int[] getRenderBufferSamples(Format format) {
        return webGL == null ? new int[0] : webGL.getRenderBufferSamples(format);
    }

    private void doInit() {
        timer = new NanoTimer();
        canvasTarget = WebBindsAsync.getRenderTarget();

        WebBinds.addResizeRenderTargetListener((width, height, pixelRatio) -> {
            canvasWidth = width;
            canvasHeight = height;
            canvasPixelRatio = DisplayScaleUtils.sanitizeScale(pixelRatio);
        });

        // Preserve the launcher title when the application uses the engine default.
        if (settings.getTitle() != null && !JmeVersion.FULL_NAME.equals(settings.getTitle())) {
            setTitle(settings.getTitle());
        }

        logger.fine("Starting WebGL renderer...");
        webGL = WebGL.create(canvasTarget, settings);
        // Canvas antialiasing is fixed at creation. Offscreen MSAA uses renderbuffers.
        settings.setSamples(1);
        needAuxiliaryFrameBuffer = settings.isGammaCorrection();
        renderer = new GLRenderer(webGL, webGL, webGL);

        renderer.initialize();

        webGL.setCaps(renderer.getCaps());

        logger.fine("sRGB: " + settings.isGammaCorrection());
        // Gamma correction on WebGL is performed explicitly by Blit.frag
        // when copying the linear RGBA16F target to the browser-managed canvas.
        // WebGL has no GL_FRAMEBUFFER_SRGB write-control toggle, so requesting
        // an sRGB default framebuffer here is both redundant and unsupported.
        renderer.setMainFrameBufferSrgb(false);
        renderer.setLinearizeSrgbImages(settings.isGammaCorrection());

        logger.fine("WebGL renderer started!");

        created.set(true);
        listener.initialize();
        if (listener instanceof com.jme3.app.Application) {
            com.jme3.app.Application app = (com.jme3.app.Application) listener;
            renderManager = app.getRenderManager();
            assetManager = app.getAssetManager();
        }
        logger.fine("WebGL created!");
    }

    private static int[] resolveCanvasSizes(float mode, int width, int height, float pixelRatio) {
        int windowWidth = Math.max(width, 1);
        int windowHeight = Math.max(height, 1);
        float density = DisplayScaleUtils.requestsHighDensityFramebuffer(mode)
                ? DisplayScaleUtils.sanitizeScale(pixelRatio)
                : 1f;
        int framebufferWidth = Math.max(Math.round(windowWidth * density), 1);
        int framebufferHeight = Math.max(Math.round(windowHeight * density), 1);
        int[] logicalSize = DisplayScaleUtils.resolveLogicalSize(mode, windowWidth, windowHeight,
                framebufferWidth, framebufferHeight, density, density);
        int renderWidth = DisplayScaleUtils.isEmulatedScaleMode(mode)
                ? Math.max(Math.round(framebufferWidth * mode), 1)
                : framebufferWidth;
        int renderHeight = DisplayScaleUtils.isEmulatedScaleMode(mode)
                ? Math.max(Math.round(framebufferHeight * mode), 1)
                : framebufferHeight;
        return new int[] {logicalSize[0], logicalSize[1], framebufferWidth, framebufferHeight, renderWidth,
                renderHeight};
    }

    private void reshapeIfNeeded() {
        int width = settings.getWidth();
        int height = settings.getHeight();
        if (canvasWidth > 0 && settings.isResizable()) {
            width = canvasWidth;
        }
        if (canvasHeight > 0 && settings.isResizable()) {
            height = canvasHeight;
        }

        int[] sizes = resolveCanvasSizes(settings.getDisplayScaleMode(), width, height, canvasPixelRatio);
        int logicalWidth = sizes[0];
        int logicalHeight = sizes[1];
        int framebufferWidth = sizes[2];
        int framebufferHeight = sizes[3];
        int renderWidth = sizes[4];
        int renderHeight = sizes[5];

        if (settings.getWidth() != logicalWidth || settings.getHeight() != logicalHeight) {
            settings.setResolution(logicalWidth, logicalHeight);
        }

        if (canvasTarget != null && (logicalTargetW != logicalWidth || logicalTargetH != logicalHeight
                || framebufferTargetW != framebufferWidth || framebufferTargetH != framebufferHeight
                || internalTargetW != renderWidth || internalTargetH != renderHeight)) {
            canvasTarget.setWidth(framebufferWidth);
            canvasTarget.setHeight(framebufferHeight);
            WebBinds.setCanvasInputSize(canvasTarget, logicalWidth, logicalHeight);
            listener.reshape(logicalWidth, logicalHeight, renderWidth, renderHeight);
            logicalTargetW = logicalWidth;
            logicalTargetH = logicalHeight;
            framebufferTargetW = framebufferWidth;
            framebufferTargetH = framebufferHeight;
            internalTargetW = renderWidth;
            internalTargetH = renderHeight;
            needAuxiliaryFrameBuffer = settings.isGammaCorrection() || renderWidth != framebufferWidth
                    || renderHeight != framebufferHeight;
        }
    }

    private boolean loop() {
        try {
            if (restartRequested.get()) {
                return false;
            }

            if (canvasTarget == null) {
                return true;
            }

            reshapeIfNeeded();

            WebBinds.toggleFullscreen(settings.isFullscreen());

            int w = internalTargetW;
            int h = internalTargetH;

            if (needAuxiliaryFrameBuffer && w > 2 && h > 2) {
                rebuildAuxiliaryFrameBufferIfNeeded(w, h);

                // Render offscreen and apply gamma correction when blitting to the canvas.

                GLRenderer gl = (GLRenderer) renderer;

                gl.setMainFrameBufferOverride(auxiliaryFrameBuffer);
                listener.update();
                gl.setMainFrameBufferOverride(null);

                if (blitMat == null) {
                    blitMat = new Material(assetManager, "Common/MatDefs/Blit/Blit.j3md");
                    blitMat.getAdditionalRenderState().setDepthTest(false);
                    blitMat.getAdditionalRenderState().setDepthWrite(false);
                    logger.info("Rebuild blit material");
                }
                blitMat.setBoolean("Srgb", settings.isGammaCorrection());

                if (blitGeom == null) {
                    blitGeom = new Picture("blit surface");
                    blitGeom.setMaterial(blitMat);
                    logger.info("Rebuild blit geometry");
                }

                if (auxiliaryFrameBufferRefreshed) {
                    blitMat.setTexture("Texture",
                            (Texture2D) auxiliaryFrameBuffer.getColorTarget(0).getTexture());
                    if (auxiliaryFrameBuffer.getSamples() <= 1) {
                        blitMat.clearParam("NumSamples");
                    } else {
                        blitMat.setInt("NumSamples", auxiliaryFrameBuffer.getSamples());
                    }
                    logger.info("Update blit material");
                    auxiliaryFrameBufferRefreshed = false;
                }
                gl.setFrameBuffer(null);
                // Binding the browser-managed default framebuffer does not
                // update GLRenderer's viewport because that framebuffer has
                // no jME FrameBuffer object carrying its dimensions. The
                // scene pass can therefore leave the viewport at a stale
                // logical size after the canvas has been resized, confining
                // the final image to the lower-left corner. Blit.vert
                // operates directly in clip space, so restoring the physical
                // drawing-buffer viewport is sufficient for this pass.
                gl.setViewPort(0, 0, framebufferTargetW, framebufferTargetH);
                blitGeom.updateGeometricState();
                renderManager.renderGeometry(blitGeom);
            } else {
                listener.update();
            }
        } catch (Throwable e) {
            logger.log(Level.SEVERE, "Error in WebGL context: " + e.getMessage(), e);
            throw new RuntimeException(e);
        }

        return true;
    }

    private void run() {
        activeContext = this;
        try {
            runLoop();
        } finally {
            created.set(false);
            if (activeContext == this) {
                activeContext = null;
            }
        }
    }

    private void runLoop() {
        doInit();
        timeThen = timer.getTime();
        FrameDiagnostics diagnostics = settings.getBoolean("WebFrameDiagnostics")
                ? new FrameDiagnostics(timeThen)
                : null;
        int next;
        while ((next = renderFrame(diagnostics)) != STOP_FRAMES) {
            if (next == WAIT_FOR_REFRESH) {
                WebBindsAsync.waitNextFrame();
            } else if (next > 0) {
                WebBindsAsync.delay(next);
            } else {
                Thread.yield();
            }
        }
    }

    private int renderFrame(FrameDiagnostics diagnostics) {
        long frameStart = timer.getTime();
        if (!loop()) {
            return STOP_FRAMES;
        }
        long timeNow = timer.getTime();
        long resolution = timer.getResolution();
        if (diagnostics != null) {
            diagnostics.record(frameStart, timeNow, resolution);
        }

        if (pingDelta < 0) {
            org.teavm.jso.core.JSPromise<?> play = WebBinds.firstFrame();
            if (play != null) {
                play.await();
                frameStart = timeNow = timeThen = timer.getTime();
            }
            WebBinds.pingFrontEnd();
            pingDelta = 0;
        }
        pingDelta += timeNow - timeThen;
        if (pingDelta >= resolution) {
            WebBinds.pingFrontEnd();
            pingDelta = 0;
        }
        timeThen = timeNow;

        return settings.isVSync() ? WAIT_FOR_REFRESH
                : frameDelayMillis(frameStart, timer.getTime(), resolution, settings.getFrameRate());
    }

    private static final class FrameDiagnostics {
        private long lastReport;
        private long measuredWork;
        private long maximumWork;
        private int measuredFrames;
        private long previousFrameStart = -1;
        private long measuredIntervals;
        private long maximumInterval;
        private int intervalCount;

        private FrameDiagnostics(long start) {
            lastReport = start;
        }

        private void record(long frameStart, long timeNow, long resolution) {
            if (previousFrameStart >= 0) {
                long interval = frameStart - previousFrameStart;
                measuredIntervals += interval;
                maximumInterval = Math.max(maximumInterval, interval);
                intervalCount++;
            }
            previousFrameStart = frameStart;
            long work = timeNow - frameStart;
            measuredWork += work;
            maximumWork = Math.max(maximumWork, work);
            measuredFrames++;
            if (timeNow - lastReport >= resolution * 5) {
                logger.info("Web frame work: count=" + measuredFrames + " averageMs="
                        + measuredWork * 1000.0 / resolution / measuredFrames + " maximumMs="
                        + maximumWork * 1000.0 / resolution + " intervalAverageMs="
                        + measuredIntervals * 1000.0 / resolution / Math.max(1, intervalCount)
                        + " intervalMaximumMs=" + maximumInterval * 1000.0 / resolution);
                measuredWork = maximumWork = 0;
                measuredIntervals = maximumInterval = 0;
                intervalCount = measuredFrames = 0;
                lastReport = timeNow;
            }
        }
    }

    private static int frameDelayMillis(long frameStart, long now, long resolution, int fps) {
        if (fps <= 0) {
            return 0;
        }
        // Pace start-to-start. The previous pre-sleep timestamp produced alternating
        // short/long frames; missed deadlines must not create catch-up render bursts.
        long remaining = resolution / fps - Math.max(0, now - frameStart);
        if (remaining <= 0) {
            return 0;
        }
        return (int) Math.max(1, (remaining * 1000 + resolution - 1) / resolution);
    }

    /**
     * Whether the browser permits document fullscreen on this page.
     */
    @JSBody(script = "return !!document.fullscreenEnabled && !!document.documentElement.requestFullscreen;")
    public static native boolean isFullscreenSupported();

    /**
     * The actual fullscreen state, including changes made by the browser.
     */
    @JSBody(script = "return document.fullscreenElement === document.documentElement;")
    public static native boolean isFullscreenActive();

    /**
     * Toggle fullscreen from an in-game button while the user gesture is active.
     * The browser may reject the request. Read isFullscreenActive() on later
     * frames instead of assuming that the asynchronous transition succeeded.
     */
    public static void toggleBrowserFullscreen() {
        WebBinds.requestFullscreenToggle();
    }

    @Override
    public void destroy(boolean waitFor) {
        // Closing a browser application returns to its launcher instead of leaving a frozen canvas.
        restart();
    }

    /**
     * Returns to the page launcher if a browser context is active.
     */
    public static void requestExit() {
        WebContext context = activeContext;
        if (context != null) {
            context.destroy(false);
        }
    }

    @Override
    public void create(boolean waitFor) {
        if (!started.compareAndSet(false, true)) {
            logger.warning("create() called when WebGL context is already created!");
            return;
        }
        new Thread(this::run, THREAD_NAME).start();
    }

    @Override
    public void restart() {
        if (restartRequested.compareAndSet(false, true)) {
            WebBinds.reloadPage();
        }
    }

    @Override
    public void setAutoFlushFrames(boolean enabled) {
    }

    @Override
    public MouseInput getMouseInput() {
        return new WebMouseInput(getOrCreateJoyInput());
    }

    @Override
    public KeyInput getKeyInput() {
        return new WebKeyInput();
    }

    @Override
    public JoyInput getJoyInput() {
        return getOrCreateJoyInput();
    }

    @JSBody(script = "return navigator.maxTouchPoints > 0;")
    private static native boolean hasTouchScreen();

    @Override
    public TouchInput getTouchInput() {
        // GUI libraries use the presence of a touch device to select their picking strategy.
        if (touchInput == null && hasTouchScreen()) {
            touchInput = new WebTouchInput(() -> canvasTarget, settings, getOrCreateJoyInput());
        }
        return touchInput;
    }

    private WebJoyInput getOrCreateJoyInput() {
        if (joyInput == null) {
            joyInput = new WebJoyInput(settings);
        }
        return joyInput;
    }

    @Override
    public void setTitle(String title) {
        WebBinds.setPageTitle(title);
    }

    @Override
    public boolean isCreated() {
        return created.get();
    }

    @Override
    public void setSettings(AppSettings settings) {
        this.settings.copyFrom(settings);
    }

    @Override
    public AppSettings getSettings() {
        return settings;
    }

    @Override
    public Renderer getRenderer() {
        return renderer;
    }

    @Override
    public Timer getTimer() {
        return timer;
    }

    @Override
    public boolean isRenderable() {
        return created.get() && !restartRequested.get();
    }

    /**
     * Returns the height of the framebuffer.
     */
    @Override
    public int getFramebufferHeight() {
        if (framebufferTargetH > 0) {
            return framebufferTargetH;
        }
        if (canvasTarget != null) {
            return canvasTarget.getHeight();
        }
        return 768;
    }

    /**
     * Returns the width of the framebuffer.
     */
    @Override
    public int getFramebufferWidth() {
        if (framebufferTargetW > 0) {
            return framebufferTargetW;
        }
        if (canvasTarget != null) {
            return canvasTarget.getWidth();
        }
        return 1024;
    }

    /**
     * Returns the screen X coordinate of the left edge of the content area.
     */
    @Override
    public int getWindowXPosition() {
        return 0;
    }

    /**
     * Returns the screen Y coordinate of the top edge of the content area.
     */
    @Override
    public int getWindowYPosition() {
        return 0;
    }

    @Override
    public Displays getDisplays() {
        Displays displayList = new Displays();

        long monitorI = 0;
        int monPos = displayList.addNewMonitor(monitorI);
        displayList.setPrimaryDisplay(monPos);
        int width = canvasTarget == null ? 1024 : canvasTarget.getWidth();
        int height = canvasTarget == null ? 768 : canvasTarget.getHeight();
        int rate = 60; // TODO: set real rate
        displayList.setInfo(monPos, "Canvas", width, height, rate);

        return displayList;
    }

    @Override
    public int getPrimaryDisplay() {
        return 0;
    }
}
