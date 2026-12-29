package com.jme3.window;

import com.jme3.input.JoyInput;
import com.jme3.input.TouchInput;
import com.jme3.input.awt.AwtKeyInput;
import com.jme3.input.awt.AwtMouseInput;
import com.jme3.system.AppSettings;
import com.jme3.system.lwjglx.LwjglxGLPlatform;
import org.lwjgl.awthacks.NonClearGraphics;
import org.lwjgl.awthacks.NonClearGraphics2D;
import org.lwjgl.opengl.awt.GLData;
import org.lwjgl.system.Platform;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

import static com.jme3.system.lwjglx.LwjglxDefaultGLPlatform.createLwjglxGLPlatform;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * A {@link Window} that renders with OpenGL into an AWT {@link Canvas},
 * using <a href="https://github.com/LWJGLX/lwjgl3-awt">LWJGLX</a>. Add
 * {@link #getCanvas()} to an AWT or Swing container to display it.
 *
 * <p>The OpenGL context is created on the first frame after the canvas is
 * shown, and is only current between {@link #beginFrame()} and
 * {@link #endFrame()}. Frames are skipped while the canvas is not showing.</p>
 *
 * <p>The canvas has no close button, so {@link #closeIfRequested()} always
 * returns false. Key and mouse input must be read from {@link #getCanvas()}.</p>
 *
 * <p>To print the effective context attributes once the context is created, set
 * {@code settings.putBoolean("GLDataEffectiveDebug", true)}. On older machines,
 * gamma correction (sRGB) can make context creation fail; disable it with
 * {@code settings.setGammaCorrection(false)}.</p>
 *
 * @author wil
 */
public class AwtCanvasWindow implements Window {

    private static final Logger LOGGER = Logger.getLogger(AwtCanvasWindow.class.getName());

    /** Type of operating system where this window is running. */
    private static final Platform OS = Platform.get();

    /**
     * An AWT canvas that supports being drawn on using OpenGL.
     */
    private class LwjglAWTGLCanvas extends Canvas {

        @Override
        public void addNotify() {
            super.addNotify();
            // the canvas can only be drawn on while it has a native peer
            synchronized (lock) {
                hasNativePeer = true;
            }
            requestFocusInWindow();
        }

        @Override
        public void removeNotify() {
            synchronized (lock) {
                // prepare for a possible re-adding
                if (OS != Platform.LINUX) {
                    deleteContext();
                }
                hasNativePeer = false;
            }
            super.removeNotify();
            if (OS == Platform.WINDOWS) {
                LOGGER.log(Level.WARNING, "Windows does not support this functionality: remove(__canvas__)");
            }
        }

        /**
         * Returns a Graphics object that ignores {@link Graphics#clearRect(int, int, int, int)}
         * calls, so that the framebuffer is not cleared by AWT/Swing internals.
         *
         * @return Graphics
         */
        @Override
        public Graphics getGraphics() {
            Graphics graphics = super.getGraphics();
            if (graphics instanceof Graphics2D) {
                return new NonClearGraphics2D((Graphics2D) graphics);
            }
            return new NonClearGraphics(graphics);
        }
    }

    private final LwjglAWTGLCanvas canvas = new LwjglAWTGLCanvas();
    private final LwjglxGLPlatform platformCanvas;
    private final int majorVersion;
    private final int minorVersion;

    private final Collection<WindowListener> listeners = new ArrayList<>();
    private AppSettings settings;

    private AwtKeyInput keyInput;
    private AwtMouseInput mouseInput;

    /** Information object used to create the OpenGL context. */
    private GLData glData;
    /** Effective data the OpenGL context was created with. */
    private final GLData effective = new GLData();
    /** The OpenGL context (LWJGL3-AWT), or NULL if not yet created. */
    private long context = NULL;
    private boolean showGLDataEffective;

    /** Guards the state shared with the AWT event thread. */
    private final Object lock = new Object();
    private boolean hasNativePeer = false;
    private boolean needResize = false;
    private int framebufferWidth = 1;
    private int framebufferHeight = 1;

    /**
     * Creates a canvas window with an OpenGL 3.2 compatibility profile context.
     */
    public AwtCanvasWindow() {
        this(3, 2);
    }

    /**
     * Creates a canvas window with the given OpenGL version. Versions 3.2 and
     * later use the compatibility profile.
     *
     * @param majorVersion the OpenGL major version
     * @param minorVersion the OpenGL minor version
     * @throws UnsupportedOperationException if the platform is not supported
     */
    public AwtCanvasWindow(int majorVersion, int minorVersion) {
        this.majorVersion = majorVersion;
        this.minorVersion = minorVersion;
        this.platformCanvas = createLwjglxGLPlatform(false);
        canvas.setIgnoreRepaint(true);

        // To determine the size of the framebuffer every time the user resizes
        // the canvas (this works if the component has a parent)
        canvas.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                synchronized (lock) {
                    GraphicsConfiguration gc = canvas.getGraphicsConfiguration();
                    if (gc == null) {
                        return;
                    }
                    AffineTransform at = gc.getDefaultTransform();
                    int fw = Math.max((int) (canvas.getWidth() * at.getScaleX()), 1);
                    int fh = Math.max((int) (canvas.getHeight() * at.getScaleY()), 1);
                    if (fw != framebufferWidth || fh != framebufferHeight) {
                        framebufferWidth = fw;
                        framebufferHeight = fh;
                        needResize = true;
                    }
                }
            }
        });
    }

    @Override
    public void create(AppSettings settings) {
        if (glData != null) {
            throw new IllegalStateException("Window is already created.");
        }
        this.settings = settings;

        GLData data = new GLData();
        data.api = GLData.API.GL;
        data.majorVersion = majorVersion;
        data.minorVersion = minorVersion;
        if (majorVersion > 3 || (majorVersion == 3 && minorVersion >= 2)) {
            data.profile = GLData.Profile.COMPATIBILITY;
        }
        if (settings.getBitsPerPixel() == 24) {
            data.redSize = 8;
            data.greenSize = 8;
            data.blueSize = 8;
        } else if (settings.getBitsPerPixel() == 16) {
            data.redSize = 5;
            data.greenSize = 6;
            data.blueSize = 5;
        }
        data.alphaSize = settings.getAlphaBits();
        data.depthSize = settings.getDepthBits();
        data.stencilSize = settings.getStencilBits();
        data.samples = settings.getSamples();
        data.stereo = settings.useStereo3D();
        data.sRGB = settings.isGammaCorrection(); // Not compatible with very old devices
        data.swapInterval = settings.isVSync() ? 1 : 0;
        data.debug = settings.isGraphicsDebug();
        glData = data;

        showGLDataEffective = settings.getBoolean("GLDataEffectiveDebug");
        LOGGER.log(Level.INFO, "Initializing LWJGL3-AWT with jMonkeyEngine\n{0}", describe(glData));

        // report the current canvas size on the next update
        synchronized (lock) {
            needResize = true;
        }

        for (WindowListener l : listeners) {
            l.windowCreated();
        }
    }

    @Override
    public void processEvents() {
        int width, height;
        synchronized (lock) {
            if (!needResize) {
                return;
            }
            needResize = false;
            width = framebufferWidth;
            height = framebufferHeight;
        }
        settings.setResolution(width, height);
        for (WindowListener l : listeners) {
            l.reshape(width, height);
        }
    }

    /**
     * Locks the AWT drawing surface and makes the OpenGL context current,
     * creating the context first if needed.
     *
     * @return false if the canvas is not showing or the context could not be made current
     */
    @Override
    public boolean beginFrame() {
        if (glData == null) {
            return false;
        }
        synchronized (lock) {
            if (!hasNativePeer) {
                if (OS != Platform.LINUX) {
                    platformCanvas.dispose();
                }
                return false;
            }
        }
        if (!canvas.isShowing()) {
            return false;
        }

        if (context == NULL) {
            try {
                context = platformCanvas.create(canvas, glData, effective);
            } catch (AWTException ex) {
                handleError("Exception while creating the OpenGL context", ex);
                return false;
            }
            if (showGLDataEffective) {
                LOGGER.log(Level.INFO, "Effective data to initialize the LWJGL3-AWT context\n{0}", describe(effective));
            }
        }

        // the AWT drawing surface must be locked while drawing on the canvas
        try {
            platformCanvas.lock(); // <- MUST lock on Linux
        } catch (AWTException ex) {
            handleError("Failed to lock Canvas", ex);
            return false;
        }
        if (!platformCanvas.makeCurrent(context)) {
            unlock();
            return false;
        }
        return true;
    }

    /**
     * Swaps the buffers, releases the OpenGL context and unlocks the AWT
     * drawing surface, so that AWT can update its threads normally.
     */
    @Override
    public void endFrame() {
        try {
            if (settings.isSwapBuffers()) {
                platformCanvas.swapBuffers();
            }
        } finally {
            platformCanvas.makeCurrent(NULL);
            unlock();
        }
        // Sync the display on some systems.
        Toolkit.getDefaultToolkit().sync();
    }

    @Override
    public boolean closeIfRequested() {
        return false;
    }

    @Override
    public void destroy() {
        if (glData == null) {
            return;
        }
        try {
            for (WindowListener l : listeners) {
                l.windowDestroying();
            }
        } finally {
            synchronized (lock) {
                if (OS != Platform.LINUX) {
                    deleteContext();
                    platformCanvas.dispose();
                }
            }
            glData = null;
        }
    }

    @Override
    public void addListener(WindowListener listener) {
        listeners.add(listener);
    }

    /**
     * Returns mouse input read from the AWT canvas.
     *
     * @return the mouse input
     */
    @Override
    public AwtMouseInput getMouseInput() {
        if (mouseInput == null) {
            mouseInput = new AwtMouseInput();
            mouseInput.setInputSource(canvas);
        }
        return mouseInput;
    }

    /**
     * Returns key input read from the AWT canvas.
     *
     * @return the key input
     */
    @Override
    public AwtKeyInput getKeyInput() {
        if (keyInput == null) {
            keyInput = new AwtKeyInput();
            keyInput.setInputSource(canvas);
        }
        return keyInput;
    }

    /**
     * Returns null: AWT has no joystick support, and GLFW joystick input
     * requires GLFW, which this window does not initialize.
     *
     * @return null
     */
    @Override
    public JoyInput getJoyInput() {
        return null;
    }

    @Override
    public TouchInput getTouchInput() {
        return null;
    }

    /**
     * Returns the AWT component that is drawn on.
     *
     * @return the canvas
     */
    public Canvas getCanvas() {
        return canvas;
    }

    /**
     * @return width of the canvas in AWT coordinates, which may differ from
     *         {@link #getFramebufferWidth() its width in pixels}
     */
    @Override
    public int getWidth() {
        return canvas.getWidth();
    }

    /**
     * @return height of the canvas in AWT coordinates, which may differ from
     *         {@link #getFramebufferHeight() its height in pixels}
     */
    @Override
    public int getHeight() {
        return canvas.getHeight();
    }

    /**
     * Returns the width of the framebuffer.
     *
     * @return width in pixels
     */
    public int getFramebufferWidth() {
        synchronized (lock) {
            return framebufferWidth;
        }
    }

    /**
     * Returns the height of the framebuffer.
     *
     * @return height in pixels
     */
    public int getFramebufferHeight() {
        synchronized (lock) {
            return framebufferHeight;
        }
    }

    private void deleteContext() {
        if (context != NULL) {
            platformCanvas.deleteContext(context);
            context = NULL;
        }
    }

    private void unlock() {
        try {
            platformCanvas.unlock(); // <- MUST unlock on Linux
        } catch (AWTException ex) {
            handleError("Failed to unlock Canvas", ex);
        }
    }

    private void handleError(String message, Exception ex) {
        if (listeners.isEmpty()) {
            LOGGER.log(Level.SEVERE, message, ex);
        } else for (WindowListener l : listeners) {
            l.handleWindowError(new Exception(message));
        }
    }

    /**
     * Returns a string with the information obtained from {@code GLData}
     * so that it can be displayed.
     *
     * @param glData context information
     * @return String
     */
    private static String describe(GLData glData) {
        return " *  Double Buffer: " + glData.doubleBuffer
                + "\n *  Stereo: " + glData.stereo
                + "\n *  Red Size: " + glData.redSize
                + "\n *  Green Size: " + glData.greenSize
                + "\n *  Blue Size: " + glData.blueSize
                + "\n *  Alpha Size: " + glData.alphaSize
                + "\n *  Depth Size: " + glData.depthSize
                + "\n *  Stencil Size: " + glData.stencilSize
                + "\n *  Accum Red Size: " + glData.accumRedSize
                + "\n *  Accum Green Size: " + glData.accumGreenSize
                + "\n *  Accum Blue Size: " + glData.accumBlueSize
                + "\n *  Accum Alpha Size: " + glData.accumAlphaSize
                + "\n *  Sample Buffers: " + glData.sampleBuffers
                + "\n *  Share Context: " + glData.shareContext
                + "\n *  Major Version: " + glData.majorVersion
                + "\n *  Minor Version: " + glData.minorVersion
                + "\n *  Forward Compatible: " + glData.forwardCompatible
                + "\n *  Profile: " + glData.profile
                + "\n *  API: " + glData.api
                + "\n *  Debug: " + glData.debug
                + "\n *  Swap Interval: " + glData.swapInterval
                + "\n *  SRGB (Gamma Correction): " + glData.sRGB
                + "\n *  Pixel Format Float: " + glData.pixelFormatFloat
                + "\n *  Context Release Behavior: " + glData.contextReleaseBehavior
                + "\n *  Color Samples NV: " + glData.colorSamplesNV
                + "\n *  Swap Group NV: " + glData.swapGroupNV
                + "\n *  Swap Barrier NV: " + glData.swapBarrierNV
                + "\n *  Robustness: " + glData.robustness
                + "\n *  Lose Context On Reset: " + glData.loseContextOnReset
                + "\n *  Context Reset Isolation: " + glData.contextResetIsolation;
    }

}
