package com.jme3.window;

import com.jme3.window.input.InputType;
import com.jme3.window.input.JoystickInput;
import com.jme3.window.input.TouchInput;
import com.jme3.window.input.glfw.GlfwJoystickInput;
import com.jme3.window.input.glfw.GlfwKeyInput;
import com.jme3.window.input.glfw.GlfwMouseInput;
import com.jme3.math.Vector2f;
import com.jme3.system.AppSettings;
import com.jme3.system.Displays;
import com.jme3.system.GlfwWindow;
import com.jme3.system.WindowSizeListener;
import com.jme3.util.BufferUtils;
import com.jme3.util.collections.SafeArrayList;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * A {@link Window} backed by a GLFW window.
 *
 * <p>By default the window is created without a client API, which is what
 * Vulkan expects. Subclasses that need an OpenGL context override
 * {@link #applyApiHints(AppSettings)} to request one, and override
 * {@link #create(AppSettings)} to make the context current afterwards.</p>
 *
 * <p>GLFW is initialized when the first window is created and terminated
 * when the last one is destroyed. GLFW requires that all of this happens on
 * the main thread on macOS.</p>
 */
public class GlfwDisplayWindow implements Window, GlfwWindow {

    private static final Logger LOGGER = Logger.getLogger(GlfwDisplayWindow.class.getName());

    private static final List<GlfwDisplayWindow> liveWindows = new ArrayList<>();
    private static GLFWErrorCallback errorCallback;

    private final SafeArrayList<WindowSizeListener> windowSizeListeners = new SafeArrayList<>(WindowSizeListener.class);
    private final Collection<WindowListener> listeners = new ArrayList<>(1);
    private AppSettings settings;
    private long window = NULL;

    private GLFWWindowFocusCallback windowFocusCallback;
    private GLFWWindowSizeCallback windowSizeCallback;
    private GLFWFramebufferSizeCallback framebufferSizeCallback;

    private GlfwKeyInput keyInput;
    private GlfwMouseInput mouseInput;
    private GlfwJoystickInput joyInput;

    // temp variables used for glfw calls
    private final int[] width = new int[1];
    private final int[] height = new int[1];

    // state maintained by the callbacks
    private boolean announced = false;
    private boolean focused = false;
    private int oldFramebufferWidth;
    private int oldFramebufferHeight;
    private final Vector2f oldScale = new Vector2f(1, 1);

    @Override
    public void create(AppSettings settings) {
        if (window != NULL) {
            throw new IllegalStateException("Window is already created.");
        }
        this.settings = settings;
        acquireGlfw(this, settings);
        try {
            glfwDefaultWindowHints();
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            glfwWindowHint(GLFW_RESIZABLE, settings.isResizable() ? GLFW_TRUE : GLFW_FALSE);
            glfwWindowHint(GLFW_REFRESH_RATE, settings.getFrequency() <= 0 ? GLFW_DONT_CARE : settings.getFrequency());
            glfwWindowHint(GLFW_COCOA_RETINA_FRAMEBUFFER, settings.isUseRetinaFrameBuffer() ? GLFW_TRUE : GLFW_FALSE);
            applyApiHints(settings);

            long monitor = settings.isFullscreen() ? getMonitor(settings.getDisplay()) : glfwGetPrimaryMonitor();
            GLFWVidMode videoMode = glfwGetVideoMode(monitor);
            int requestWidth = settings.getWindowWidth();
            int requestHeight = settings.getWindowHeight();
            if (requestWidth <= 0 || requestHeight <= 0) {
                requestWidth = videoMode.width();
                requestHeight = videoMode.height();
            }
            int x = GLFW_ANY_POSITION;
            int y = GLFW_ANY_POSITION;
            if (!settings.isFullscreen()) {
                if (settings.getCenterWindow()) {
                    x = (videoMode.width() - requestWidth) / 2;
                    y = (videoMode.height() - requestHeight) / 2;
                } else {
                    x = settings.getWindowXPosition();
                    y = settings.getWindowYPosition();
                }
                glfwWindowHint(GLFW_POSITION_X, x);
                glfwWindowHint(GLFW_POSITION_Y, y);
            }

            window = glfwCreateWindow(requestWidth, requestHeight, settings.getTitle(),
                    settings.isFullscreen() ? monitor : NULL, NULL);
            if (window == NULL) {
                throw new RuntimeException("Failed to create the GLFW window.");
            }

            glfwSetWindowFocusCallback(window, windowFocusCallback = new GLFWWindowFocusCallback() {
                @Override
                public void invoke(long window, boolean focus) {
                    onFocusChanged(focus);
                }
            });

            // in case the position hints were ignored; Wayland does not support positioning
            if (!settings.isFullscreen() && glfwGetPlatform() != GLFW_PLATFORM_WAYLAND) {
                glfwSetWindowPos(window, x, y);
            }

            setWindowIcon(settings);
            glfwShowWindow(window);

            // HACK: the framebuffer seems to be initialized with the wrong size
            // on some HiDPI platforms until glfwPollEvents is called 2 or 3 times
            for (int i = 0; i < 4; i++) glfwPollEvents();

            glfwSetWindowSizeCallback(window, windowSizeCallback = new GLFWWindowSizeCallback() {
                @Override
                public void invoke(long window, int width, int height) {
                    updateSizes();
                }
            });
            glfwSetFramebufferSizeCallback(window, framebufferSizeCallback = new GLFWFramebufferSizeCallback() {
                @Override
                public void invoke(long window, int width, int height) {
                    updateSizes();
                }
            });
            updateSizes();
            onCreate();
            initializeInputs();
        } catch (RuntimeException ex) {
            destroy();
            throw ex;
        }

        announced = true;
        for (WindowListener l : listeners) {
            l.windowCreated();
        }
    }

    @Override
    public void processEvents() {
        glfwPollEvents();
    }

    @Override
    public boolean closeIfRequested() {
        if (window == NULL || !glfwWindowShouldClose(window)) {
            return false;
        }
        // consume the request, so a declined close is not reported again every frame
        glfwSetWindowShouldClose(window, false);
        return true;
    }

    @Override
    public void destroy() {
        if (!liveWindows.contains(this)) {
            return;
        }
        try {
            // listeners only hear about a window they were told was created
            if (announced) {
                announced = false;
                for (WindowListener l : listeners) {
                    l.windowDestroying();
                }
            }
            onDestroy();
        } finally {
            // input callbacks are set on the window handle, and joysticks need GLFW
            destroyInputs();
            if (windowFocusCallback != null) {
                windowFocusCallback.close();
                windowFocusCallback = null;
            }
            if (windowSizeCallback != null) {
                windowSizeCallback.close();
                windowSizeCallback = null;
            }
            if (framebufferSizeCallback != null) {
                framebufferSizeCallback.close();
                framebufferSizeCallback = null;
            }
            if (window != NULL) {
                glfwDestroyWindow(window);
                window = NULL;
            }
            releaseGlfw(this);
        }
    }

    /**
     * Called at the end of {@link #create(AppSettings)}, once the native window
     * exists and before {@link WindowListener#windowCreated()} is called.
     * Subclasses create what depends on the native window here. If this throws,
     * the window is destroyed.
     */
    protected void onCreate() {}

    /**
     * Called by {@link #destroy()} after {@link WindowListener#windowDestroying()}
     * and before the native window is destroyed. Subclasses destroy what was
     * created in {@link #onCreate()} here. Also called if creation fails, so
     * it must handle partially created state.
     */
    protected void onDestroy() {}

    /**
     * Sets the window hints that depend on the graphics API. Called after
     * the default hints are set and before the window is created.
     *
     * @param settings the settings the window is being created with
     */
    protected void applyApiHints(AppSettings settings) {
        glfwWindowHint(GLFW_CLIENT_API, GLFW_NO_API);
    }

    @Override
    public void addListener(WindowListener listener) {
        listeners.add(listener);
    }

    /**
     * Returns the mouse input of this window. It is initialized while the
     * window is created, and destroyed while the window is destroyed.
     *
     * @return the mouse input
     */
    @Override
    public GlfwMouseInput getMouseInput() {
        if (mouseInput == null) {
            mouseInput = new GlfwMouseInput(this);
            initializeInput(mouseInput);
        }
        return mouseInput;
    }

    /**
     * Returns the key input of this window. It is initialized while the
     * window is created, and destroyed while the window is destroyed.
     *
     * @return the key input
     */
    @Override
    public GlfwKeyInput getKeyInput() {
        if (keyInput == null) {
            keyInput = new GlfwKeyInput(this);
            initializeInput(keyInput);
        }
        return keyInput;
    }

    /**
     * Returns the joystick input of this window. It is initialized while the
     * window is created, and destroyed while the window is destroyed.
     *
     * @return the joystick input
     */
    @Override
    public JoystickInput getJoyInput() {
        if (joyInput == null) {
            joyInput = new GlfwJoystickInput();
            initializeInput(joyInput);
        }
        return joyInput;
    }

    /**
     * Initializes every input requested so far. Inputs requested before the
     * window is created, typically to construct an InputManager, are
     * initialized here; inputs requested afterwards are initialized right away.
     */
    private void initializeInputs() {
        initializeInput(keyInput);
        initializeInput(mouseInput);
        initializeInput(joyInput);
    }

    private void initializeInput(InputType input) {
        // inputs set callbacks on the window handle, so they wait until it exists
        if (input != null && window != NULL && !input.isInitialized()) {
            input.initialize();
        }
    }

    private void destroyInputs() {
        for (InputType input : new InputType[] {keyInput, mouseInput, joyInput}) {
            if (input == null || !input.isInitialized()) {
                continue;
            }
            try {
                input.destroy();
            } catch (RuntimeException ex) {
                LOGGER.log(Level.SEVERE, "Failed to destroy input " + input + ".", ex);
            }
        }
    }

    @Override
    public TouchInput getTouchInput() {
        return null;
    }

    /**
     * Returns the GLFW handle of this window.
     *
     * @return the handle, or {@code NULL} (0) if the window is not created
     */
    @Override
    public long getWindowHandle() {
        return window;
    }

    /**
     * Get the window content scale, for HiDPI support.
     *
     * @param store A vector to store the result, or null for a new vector
     * @return The window content scale
     * @see <a href="https://www.glfw.org/docs/latest/window_guide.html#window_scale">Window content scale</a>
     */
    @Override
    public Vector2f getWindowContentScale(Vector2f store) {
        if (store == null) store = new Vector2f();
        glfwGetFramebufferSize(window, width, height);
        store.set(width[0], height[0]);
        glfwGetWindowSize(window, width, height);
        store.x /= width[0];
        store.y /= height[0];
        return store;
    }

    @Override
    public void registerWindowSizeListener(WindowSizeListener listener) {
        windowSizeListeners.add(listener);
    }

    @Override
    public void removeWindowSizeListener(WindowSizeListener listener) {
        windowSizeListeners.remove(listener);
    }

    public void setTitle(String title) {
        if (window != NULL) {
            glfwSetWindowTitle(window, title);
        }
    }

    /**
     * @return width of the window in screen coordinates, which may differ from
     *         {@link #getFramebufferWidth() its width in pixels}
     */
    @Override
    public int getWidth() {
        glfwGetWindowSize(window, width, height);
        return width[0];
    }

    /**
     * @return height of the window in screen coordinates, which may differ from
     *         {@link #getFramebufferHeight() its height in pixels}
     */
    @Override
    public int getHeight() {
        glfwGetWindowSize(window, width, height);
        return height[0];
    }

    public int getFramebufferWidth() {
        glfwGetFramebufferSize(window, width, height);
        return width[0];
    }

    public int getFramebufferHeight() {
        glfwGetFramebufferSize(window, width, height);
        return height[0];
    }

    /**
     * Returns the screen X coordinate of the left edge of the content area.
     *
     * @return the screen X coordinate
     */
    public int getWindowXPosition() {
        glfwGetWindowPos(window, width, height);
        return width[0];
    }

    /**
     * Returns the screen Y coordinate of the top edge of the content area.
     *
     * @return the screen Y coordinate
     */
    public int getWindowYPosition() {
        glfwGetWindowPos(window, width, height);
        return height[0];
    }

    /**
     * Returns all connected displays, with their resolution and refresh rate.
     * GLFW must be initialized, which is the case while any window is created.
     *
     * @return the connected displays
     */
    public Displays getDisplays() {
        PointerBuffer monitors = glfwGetMonitors();
        long primary = glfwGetPrimaryMonitor();
        Displays displays = new Displays();
        for (int i = 0; i < monitors.limit(); i++) {
            long monitor = monitors.get(i);
            int pos = displays.addNewMonitor(monitor);
            if (monitor == primary) displays.setPrimaryDisplay(pos);
            GLFWVidMode mode = glfwGetVideoMode(monitor);
            displays.setInfo(pos, glfwGetMonitorName(monitor), mode.width(), mode.height(), mode.refreshRate());
        }
        return displays;
    }

    /**
     * Returns the index of the primary display in {@link #getDisplays()}.
     *
     * @return the index, or -1 if the primary display is not found
     */
    public int getPrimaryDisplay() {
        long primary = glfwGetPrimaryMonitor();
        Displays displays = getDisplays();
        for (int i = 0; i < displays.size(); i++) {
            if (displays.get(i).getDisplay() == primary) return i;
        }
        LOGGER.log(Level.SEVERE, "Couldn't locate Primary Monitor in the list of Monitors.");
        return -1;
    }

    private void onFocusChanged(boolean focus) {
        if (focused == focus) {
            return;
        }
        focused = focus;
        for (WindowListener l : listeners) {
            if (focus) l.gainFocus();
            else l.loseFocus();
        }
    }

    private void updateSizes() {
        // framebuffer size (resolution) may differ from window size (e.g. HiDPI)
        glfwGetWindowSize(window, width, height);
        int windowWidth = Math.max(width[0], 1);
        int windowHeight = Math.max(height[0], 1);
        if (settings.getWindowWidth() != windowWidth || settings.getWindowHeight() != windowHeight) {
            settings.setWindowSize(windowWidth, windowHeight);
            for (WindowSizeListener l : windowSizeListeners.getArray()) {
                l.onWindowSizeChanged(windowWidth, windowHeight);
            }
        }

        glfwGetFramebufferSize(window, width, height);
        int framebufferWidth = width[0];
        int framebufferHeight = height[0];
        if (framebufferWidth != oldFramebufferWidth || framebufferHeight != oldFramebufferHeight) {
            settings.setResolution(framebufferWidth, framebufferHeight);
            for (WindowListener l : listeners) {
                l.reshape(framebufferWidth, framebufferHeight);
            }
            oldFramebufferWidth = framebufferWidth;
            oldFramebufferHeight = framebufferHeight;
        }

        float xScale = (float) framebufferWidth / windowWidth;
        float yScale = (float) framebufferHeight / windowHeight;
        if (oldScale.x != xScale || oldScale.y != yScale) {
            for (WindowListener l : listeners) {
                l.rescale(xScale, yScale);
            }
            oldScale.set(xScale, yScale);
        }
    }

    /**
     * Sets the icons from the settings on this window.
     *
     * @param settings settings for getting the icons
     */
    private void setWindowIcon(AppSettings settings) {
        if (glfwGetPlatform() == GLFW_PLATFORM_WAYLAND) {
            // Wayland doesn't support custom icons.
            return;
        }
        Object[] icons = settings.getIcons();
        if (icons == null) return;
        try (GLFWImage.Buffer iconSet = GLFWImage.malloc(icons.length)) {
            for (int i = icons.length - 1; i >= 0; i--) {
                iconSet.put(i, imageToGLFWImage((BufferedImage) icons[i]));
            }
            glfwSetWindowIcon(window, iconSet);
        }
    }

    /**
     * Convert the {@link BufferedImage} to the {@link GLFWImage}.
     */
    private static GLFWImage imageToGLFWImage(BufferedImage image) {
        if (image.getType() != BufferedImage.TYPE_INT_ARGB_PRE) {
            BufferedImage convertedImage = new BufferedImage(
                    image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D graphics = convertedImage.createGraphics();
            graphics.drawImage(image, 0, 0, image.getWidth(), image.getHeight(), null);
            graphics.dispose();
            image = convertedImage;
        }

        ByteBuffer buffer = BufferUtils.createByteBuffer(image.getWidth() * image.getHeight() * 4);
        for (int i = 0; i < image.getHeight(); i++) {
            for (int j = 0; j < image.getWidth(); j++) {
                int colorSpace = image.getRGB(j, i);
                buffer.put((byte) ((colorSpace << 8) >> 24));
                buffer.put((byte) ((colorSpace << 16) >> 24));
                buffer.put((byte) ((colorSpace << 24) >> 24));
                buffer.put((byte) (colorSpace >> 24));
            }
        }
        buffer.flip();

        GLFWImage result = GLFWImage.create();
        result.set(image.getWidth(), image.getHeight(), buffer);
        return result;
    }

    private static long getMonitor(int index) {
        PointerBuffer monitors = glfwGetMonitors();
        if (monitors != null && index >= 0 && index < monitors.limit()) {
            return monitors.get(index);
        }
        LOGGER.log(Level.SEVERE, "Display {0} not found, using the primary display.", index);
        return glfwGetPrimaryMonitor();
    }

    /**
     * Returns true while GLFW is initialized, which is the case while any
     * GLFW window is created.
     *
     * @return true if GLFW is initialized
     */
    protected static boolean isGlfwInitialized() {
        return !liveWindows.isEmpty();
    }

    private static void acquireGlfw(GlfwDisplayWindow window, AppSettings settings) {
        liveWindows.add(window);
        if (liveWindows.size() > 1) {
            return;
        }
        // GLFW errors are not tied to a window, so they are reported to every live window
        glfwSetErrorCallback(errorCallback = new GLFWErrorCallback() {
            @Override
            public void invoke(int error, long description) {
                String message = getDescription(description);
                boolean handled = false;
                for (GlfwDisplayWindow w : liveWindows.toArray(new GlfwDisplayWindow[0])) {
                    for (WindowListener l : w.listeners) {
                        l.handleWindowError(new Exception(message));
                        handled = true;
                    }
                }
                if (!handled) {
                    LOGGER.log(Level.SEVERE, "GLFW error {0}: {1}", new Object[] {error, message});
                }
            }
        });
        if (glfwPlatformSupported(GLFW_PLATFORM_WAYLAND)) {
            // Disables the libdecor bar when creating a fullscreen window
            // https://www.glfw.org/docs/latest/intro_guide.html#init_hints_wayland
            glfwInitHint(GLFW_WAYLAND_LIBDECOR, settings.isFullscreen() ? GLFW_WAYLAND_DISABLE_LIBDECOR : GLFW_WAYLAND_PREFER_LIBDECOR);
        }
        if (!glfwInit()) {
            releaseGlfw(window);
            throw new IllegalStateException("Unable to initialize GLFW.");
        }
    }

    private static void releaseGlfw(GlfwDisplayWindow window) {
        liveWindows.remove(window);
        if (!liveWindows.isEmpty()) {
            return;
        }
        glfwTerminate();
        glfwSetErrorCallback(null);
        errorCallback.close();
        errorCallback = null;
    }

}
