package com.jme3.window;

import com.jme3.math.Vector2f;
import com.jme3.system.AppSettings;
import com.jme3.system.Displays;
import com.jme3.util.BufferUtils;
import com.jme3.util.collections.SafeArrayList;
import com.jme3.input.TouchInput;
import com.jme3.input.sdl.SdlJoystickInput;
import com.jme3.input.sdl.SdlKeyInput;
import com.jme3.input.sdl.SdlMouseInput;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDL_DisplayMode;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.sdl.SDL_Surface;
import org.lwjgl.system.MemoryStack;

import java.awt.image.BufferedImage;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.sdl.SDLError.SDL_GetError;
import static org.lwjgl.sdl.SDLEvents.*;
import static org.lwjgl.sdl.SDLHints.*;
import static org.lwjgl.sdl.SDLInit.*;
import static org.lwjgl.sdl.SDLPixels.SDL_PIXELFORMAT_RGBA32;
import static org.lwjgl.sdl.SDLSurface.*;
import static org.lwjgl.sdl.SDLVideo.*;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * A {@link Window} backed by an SDL3 window.
 *
 * <p>By default the window is created without a graphics API, which is what
 * Vulkan expects. Subclasses that need a graphics API override
 * {@link #applyApiHints(AppSettings)} to request one, and override
 * {@link #onCreate()} to create what depends on the native window, such as
 * an OpenGL context or a Vulkan surface.</p>
 *
 * <p>The SDL video subsystem is initialized when a window is created and shut
 * down when the last one is destroyed. SDL requires that all of this happens
 * on the main thread on macOS.</p>
 *
 * <p>SDL has a single event queue for all windows. {@link #processEvents()}
 * drains it and gives every event to every live window, and each window and
 * input only acts on the events addressed to its window.</p>
 */
public class SdlDisplayWindow implements Window, SdlWindow {

    private static final Logger LOGGER = Logger.getLogger(SdlDisplayWindow.class.getName());

    /**
     * Subsystems every window needs. SDL counts initializations, so each window
     * initializes them on creation and quits them on destruction.
     */
    private static final int SUBSYSTEMS = SDL_INIT_VIDEO | SDL_INIT_EVENTS;

    private static final List<SdlDisplayWindow> liveWindows = new ArrayList<>();

    private final SafeArrayList<WindowSizeListener> windowSizeListeners = new SafeArrayList<>(WindowSizeListener.class);
    private final Collection<WindowListener> listeners = new ArrayList<>(1);
    private AppSettings settings;
    private long window = NULL;
    private int windowId = 0;

    private SdlKeyInput keyInput;
    private SdlMouseInput mouseInput;
    private SdlJoystickInput joyInput;

    // state maintained by the event handler
    private boolean announced = false;
    private boolean focused = false;
    private boolean closeRequested = false;
    private boolean sizesChanged = false;
    private int oldFramebufferWidth;
    private int oldFramebufferHeight;
    private final Vector2f oldScale = new Vector2f(1, 1);

    @Override
    public void create(AppSettings settings) {
        if (window != NULL) {
            throw new IllegalStateException("Window is already created.");
        }
        this.settings = settings;
        acquireSdl(this, settings);
        try {
            long flags = SDL_WINDOW_HIDDEN | applyApiHints(settings);
            if (settings.isResizable()) {
                flags |= SDL_WINDOW_RESIZABLE;
            }
            if (settings.isUseRetinaFrameBuffer()) {
                flags |= SDL_WINDOW_HIGH_PIXEL_DENSITY;
            }

            int display = settings.isFullscreen() ? getDisplayId(settings.getDisplay()) : SDL_GetPrimaryDisplay();
            int requestWidth = settings.getWindowWidth();
            int requestHeight = settings.getWindowHeight();
            if (requestWidth <= 0 || requestHeight <= 0) {
                SDL_DisplayMode videoMode = SDL_GetCurrentDisplayMode(display);
                requestWidth = videoMode != null ? videoMode.w() : 1280;
                requestHeight = videoMode != null ? videoMode.h() : 720;
            }

            window = SDL_CreateWindow(settings.getTitle(), requestWidth, requestHeight, flags);
            if (window == NULL) {
                throw new RuntimeException("Failed to create the SDL window: " + SDL_GetError());
            }
            windowId = SDL_GetWindowID(window);

            if (settings.isFullscreen()) {
                enterFullscreen(display, requestWidth, requestHeight);
            } else if (settings.getCenterWindow()) {
                SDL_SetWindowPosition(window, SDL_WINDOWPOS_CENTERED_DISPLAY(display), SDL_WINDOWPOS_CENTERED_DISPLAY(display));
            } else {
                // ignored where positioning is not supported, such as on Wayland
                SDL_SetWindowPosition(window, settings.getWindowXPosition(), settings.getWindowYPosition());
            }

            setWindowIcon(settings);
            SDL_ShowWindow(window);

            // HACK: the framebuffer seems to be initialized with the wrong size
            // on some HiDPI platforms until events are polled 2 or 3 times
            for (int i = 0; i < 4; i++) pumpEvents();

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
        pumpEvents();
    }

    @Override
    public boolean closeIfRequested() {
        if (window == NULL || !closeRequested) {
            return false;
        }
        // consume the request, so a declined close is not reported again every frame
        closeRequested = false;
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
            // inputs use the window handle, so they are destroyed first
            destroyInputs();
            if (window != NULL) {
                SDL_DestroyWindow(window);
                window = NULL;
                windowId = 0;
            }
            closeRequested = false;
            sizesChanged = false;
            focused = false;
            releaseSdl(this);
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
     * Prepares SDL for the graphics API and returns the window flags that
     * request it, such as {@code SDL_WINDOW_VULKAN} or {@code SDL_WINDOW_OPENGL}.
     * Called once SDL is initialized and before the window is created, so
     * subclasses can also set API attributes here, such as OpenGL attributes.
     *
     * @param settings the settings the window is being created with
     * @return the window flags for the graphics API; 0 requests no graphics API
     */
    protected long applyApiHints(AppSettings settings) {
        return 0L;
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
    public SdlMouseInput getMouseInput() {
        if (mouseInput == null) {
            mouseInput = new SdlMouseInput(this);
            initializeInputs();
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
    public SdlKeyInput getKeyInput() {
        if (keyInput == null) {
            keyInput = new SdlKeyInput(this);
            initializeInputs();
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
    public SdlJoystickInput getJoyInput() {
        if (joyInput == null) {
            joyInput = new SdlJoystickInput(this::getSettings);
            initializeInputs();
        }
        return joyInput;
    }

    /**
     * Initializes every input requested so far. Inputs requested before the
     * window is created, typically to construct an InputManager, are
     * initialized when it is created; inputs requested afterwards are
     * initialized right away.
     */
    private void initializeInputs() {
        // inputs use the window handle, so they wait until it exists
        if (window == NULL) {
            return;
        }
        if (keyInput != null && !keyInput.isInitialized()) {
            keyInput.initialize();
        }
        if (mouseInput != null && !mouseInput.isInitialized()) {
            mouseInput.initialize();
        }
        if (joyInput != null && !joyInput.isInitialized()) {
            joyInput.initialize();
        }
    }

    private void destroyInputs() {
        try {
            if (keyInput != null && keyInput.isInitialized()) keyInput.destroy();
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Failed to destroy key input.", ex);
        }
        try {
            if (mouseInput != null && mouseInput.isInitialized()) mouseInput.destroy();
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Failed to destroy mouse input.", ex);
        }
        try {
            if (joyInput != null && joyInput.isInitialized()) joyInput.destroy();
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Failed to destroy joystick input.", ex);
        }
    }

    @Override
    public TouchInput getTouchInput() {
        return null;
    }

    /**
     * Returns the {@code SDL_Window} handle of this window.
     *
     * @return the handle, or {@code NULL} (0) if the window is not created
     */
    @Override
    public long getWindowHandle() {
        return window;
    }

    /**
     * Returns the SDL window ID of this window, which identifies it in SDL events.
     *
     * @return the window ID, or 0 if the window is not created
     */
    @Override
    public int getWindowId() {
        return windowId;
    }

    @Override
    public AppSettings getSettings() {
        return settings;
    }

    /**
     * Get the window content scale, for HiDPI support: the size of the
     * framebuffer in pixels divided by the size of the window in screen coordinates.
     *
     * @param store A vector to store the result, or null for a new vector
     * @return The window content scale
     */
    @Override
    public Vector2f getWindowContentScale(Vector2f store) {
        if (store == null) store = new Vector2f();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            SDL_GetWindowSizeInPixels(window, w, h);
            store.set(w.get(0), h.get(0));
            SDL_GetWindowSize(window, w, h);
            store.x /= Math.max(w.get(0), 1);
            store.y /= Math.max(h.get(0), 1);
        }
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

    /**
     * Sets the window title.
     *
     * @param title title
     */
    public void setTitle(String title) {
        if (window != NULL) {
            SDL_SetWindowTitle(window, title);
        }
    }

    /**
     * @return width of the window in screen coordinates, which may differ from
     *         {@link #getFramebufferWidth() its width in pixels}
     */
    @Override
    public int getWidth() {
        return getWindowSize()[0];
    }

    /**
     * @return height of the window in screen coordinates, which may differ from
     *         {@link #getFramebufferHeight() its height in pixels}
     */
    @Override
    public int getHeight() {
        return getWindowSize()[1];
    }

    /**
     * Returns the width of the framebuffer.
     *
     * @return width in pixels
     */
    public int getFramebufferWidth() {
        return getFramebufferSize()[0];
    }

    /**
     * Returns the height of the framebuffer.
     *
     * @return height in pixels
     */
    public int getFramebufferHeight() {
        return getFramebufferSize()[1];
    }

    /**
     * Returns the screen X coordinate of the left edge of the content area.
     *
     * @return the screen X coordinate
     */
    public int getWindowXPosition() {
        return getWindowPosition()[0];
    }

    /**
     * Returns the screen Y coordinate of the top edge of the content area.
     *
     * @return the screen Y coordinate
     */
    public int getWindowYPosition() {
        return getWindowPosition()[1];
    }

    /**
     * Returns all connected displays, with their resolution and refresh rate.
     * The SDL video subsystem must be initialized, which is the case while
     * any window is created.
     *
     * @return the connected displays
     */
    public Displays getDisplays() {
        Displays displays = new Displays();
        IntBuffer ids = SDL_GetDisplays();
        if (ids == null) {
            return displays;
        }
        int primary = SDL_GetPrimaryDisplay();
        try {
            for (int i = 0; i < ids.limit(); i++) {
                int id = ids.get(i);
                int pos = displays.addNewMonitor(id);
                if (id == primary) displays.setPrimaryDisplay(pos);
                SDL_DisplayMode mode = SDL_GetCurrentDisplayMode(id);
                String name = SDL_GetDisplayName(id);
                if (name == null || name.trim().isEmpty()) {
                    name = "Display " + i;
                }
                displays.setInfo(pos, name,
                        mode != null ? mode.w() : 0,
                        mode != null ? mode.h() : 0,
                        mode != null ? Math.round(mode.refresh_rate()) : 0);
            }
        } finally {
            SDLStdinc.SDL_free(ids);
        }
        return displays;
    }

    /**
     * Returns the index of the primary display in {@link #getDisplays()}.
     *
     * @return the index, or -1 if the primary display is not found
     */
    public int getPrimaryDisplay() {
        int primary = SDL_GetPrimaryDisplay();
        Displays displays = getDisplays();
        for (int i = 0; i < displays.size(); i++) {
            if (displays.get(i).getDisplay() == primary) return i;
        }
        LOGGER.log(Level.SEVERE, "Couldn't locate Primary Display in the list of Displays.");
        return -1;
    }

    /**
     * Handles an event from the SDL event queue. Every live window receives
     * every event, so events addressed to other windows are ignored.
     */
    private void handleEvent(SDL_Event event) {
        int type = event.type();
        if (type == SDL_EVENT_QUIT) {
            // application-wide quit request, e.g. from the OS; every window is asked to close
            closeRequested = true;
        } else if (type >= SDL_EVENT_WINDOW_FIRST && type <= SDL_EVENT_WINDOW_LAST
                && event.window().windowID() == windowId) {
            switch (type) {
                case SDL_EVENT_WINDOW_FOCUS_GAINED:
                    onFocusChanged(true);
                    break;
                case SDL_EVENT_WINDOW_FOCUS_LOST:
                    onFocusChanged(false);
                    break;
                case SDL_EVENT_WINDOW_CLOSE_REQUESTED:
                    closeRequested = true;
                    break;
                case SDL_EVENT_WINDOW_RESIZED:
                case SDL_EVENT_WINDOW_PIXEL_SIZE_CHANGED:
                case SDL_EVENT_WINDOW_DISPLAY_SCALE_CHANGED:
                    // several of these arrive together, so sizes are updated once the queue is drained
                    sizesChanged = true;
                    break;
                default:
                    break;
            }
        }
        // inputs filter events by window ID themselves
        if (keyInput != null && keyInput.isInitialized()) {
            keyInput.onSDLEvent(event);
        }
        if (mouseInput != null && mouseInput.isInitialized()) {
            mouseInput.onSDLEvent(event);
        }
        if (joyInput != null && joyInput.isInitialized()) {
            joyInput.onSDLEvent(event);
        }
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
        sizesChanged = false;
        // framebuffer size (resolution) may differ from window size (e.g. HiDPI)
        int[] size = getWindowSize();
        int windowWidth = Math.max(size[0], 1);
        int windowHeight = Math.max(size[1], 1);
        if (settings.getWindowWidth() != windowWidth || settings.getWindowHeight() != windowHeight) {
            settings.setWindowSize(windowWidth, windowHeight);
            for (WindowSizeListener l : windowSizeListeners.getArray()) {
                l.onWindowSizeChanged(windowWidth, windowHeight);
            }
        }

        size = getFramebufferSize();
        int framebufferWidth = size[0];
        int framebufferHeight = size[1];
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

    private int[] getWindowSize() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            if (!SDL_GetWindowSize(window, w, h)) {
                return new int[2];
            }
            return new int[] {w.get(0), h.get(0)};
        }
    }

    private int[] getFramebufferSize() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            if (!SDL_GetWindowSizeInPixels(window, w, h)) {
                return new int[2];
            }
            return new int[] {w.get(0), h.get(0)};
        }
    }

    private int[] getWindowPosition() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer x = stack.mallocInt(1);
            IntBuffer y = stack.mallocInt(1);
            if (!SDL_GetWindowPosition(window, x, y)) {
                return new int[2];
            }
            return new int[] {x.get(0), y.get(0)};
        }
    }

    /**
     * Makes the window exclusive fullscreen on the display, with the display
     * mode closest to the requested size and the settings' refresh rate.
     * Falls back to borderless fullscreen if no such mode can be set.
     */
    private void enterFullscreen(int display, int width, int height) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // the window goes fullscreen on the display it is on
            SDL_Rect bounds = SDL_Rect.malloc(stack);
            if (SDL_GetDisplayBounds(display, bounds)) {
                SDL_SetWindowPosition(window, bounds.x(), bounds.y());
            }
            SDL_DisplayMode mode = SDL_DisplayMode.malloc(stack);
            float refreshRate = Math.max(settings.getFrequency(), 0);
            if (!SDL_GetClosestFullscreenDisplayMode(display, width, height, refreshRate,
                    settings.isUseRetinaFrameBuffer(), mode) || !SDL_SetWindowFullscreenMode(window, mode)) {
                LOGGER.log(Level.WARNING, "No exclusive fullscreen mode for {0}x{1}@{2}Hz, using borderless fullscreen: {3}",
                        new Object[] {width, height, refreshRate, SDL_GetError()});
                nSDL_SetWindowFullscreenMode(window, NULL);
            }
        }
        if (!SDL_SetWindowFullscreen(window, true)) {
            throw new RuntimeException("Unable to enter fullscreen: " + SDL_GetError());
        }
    }

    /**
     * Sets the icons from the settings on this window. The first icon is
     * used as the window icon, and the others as alternate sizes of it.
     *
     * @param settings settings for getting the icons
     */
    private void setWindowIcon(AppSettings settings) {
        Object[] icons = settings.getIcons();
        if (icons == null || icons.length == 0) return;
        // SDL surfaces reference these pixels without copying them
        List<ByteBuffer> pixels = new ArrayList<>(icons.length);
        List<SDL_Surface> surfaces = new ArrayList<>(icons.length);
        try {
            for (Object icon : icons) {
                BufferedImage image = (BufferedImage) icon;
                ByteBuffer buffer = imageToRgba(image);
                pixels.add(buffer);
                SDL_Surface surface = SDL_CreateSurfaceFrom(image.getWidth(), image.getHeight(),
                        SDL_PIXELFORMAT_RGBA32, buffer, image.getWidth() * 4);
                if (surface == null) {
                    LOGGER.log(Level.WARNING, "Unable to create window icon: {0}", SDL_GetError());
                } else {
                    surfaces.add(surface);
                }
            }
            if (surfaces.isEmpty()) return;
            SDL_Surface primary = surfaces.get(0);
            for (int i = 1; i < surfaces.size(); i++) {
                SDL_AddSurfaceAlternateImage(primary, surfaces.get(i));
            }
            if (!SDL_SetWindowIcon(window, primary)) {
                // e.g. Wayland compositors without support for custom icons
                LOGGER.log(Level.FINE, "Unable to set window icon: {0}", SDL_GetError());
            }
        } finally {
            for (SDL_Surface surface : surfaces) {
                SDL_DestroySurface(surface);
            }
            Reference.reachabilityFence(pixels);
        }
    }

    /**
     * Converts the image to RGBA bytes, one byte per channel.
     */
    private static ByteBuffer imageToRgba(BufferedImage image) {
        ByteBuffer buffer = BufferUtils.createByteBuffer(image.getWidth() * image.getHeight() * 4);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                // non-premultiplied ARGB
                int argb = image.getRGB(x, y);
                buffer.put((byte) (argb >> 16));
                buffer.put((byte) (argb >> 8));
                buffer.put((byte) argb);
                buffer.put((byte) (argb >> 24));
            }
        }
        buffer.flip();
        return buffer;
    }

    private static int getDisplayId(int index) {
        IntBuffer ids = SDL_GetDisplays();
        if (ids != null) {
            try {
                if (index >= 0 && index < ids.limit()) {
                    return ids.get(index);
                }
            } finally {
                SDLStdinc.SDL_free(ids);
            }
        }
        LOGGER.log(Level.SEVERE, "Display {0} not found, using the primary display.", index);
        return SDL_GetPrimaryDisplay();
    }

    /**
     * Drains the SDL event queue, giving every event to every live window,
     * then updates the sizes of windows that were resized.
     */
    private static void pumpEvents() {
        SdlDisplayWindow[] windows = liveWindows.toArray(new SdlDisplayWindow[0]);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            SDL_Event event = SDL_Event.malloc(stack);
            while (SDL_PollEvent(event)) {
                for (SdlDisplayWindow w : windows) {
                    w.handleEvent(event);
                }
            }
        }
        for (SdlDisplayWindow w : windows) {
            if (w.sizesChanged && w.window != NULL) {
                w.updateSizes();
            }
        }
    }

    private static void acquireSdl(SdlDisplayWindow window, AppSettings settings) {
        if (liveWindows.isEmpty()) {
            // hints only take effect before the video subsystem is initialized
            // closing the last window is reported as a close request, not as a quit
            SDL_SetHint(SDL_HINT_QUIT_ON_LAST_WINDOW_CLOSE, "0");
            if (settings.isFullscreen()) {
                // disables the libdecor bar on fullscreen Wayland windows
                SDL_SetHint(SDL_HINT_VIDEO_WAYLAND_ALLOW_LIBDECOR, "0");
            } else {
                SDL_SetHint(SDL_HINT_VIDEO_WAYLAND_PREFER_LIBDECOR, "1");
            }
        }
        if (!SDL_InitSubSystem(SUBSYSTEMS)) {
            throw new IllegalStateException("Unable to initialize SDL: " + SDL_GetError());
        }
        liveWindows.add(window);
    }

    private static void releaseSdl(SdlDisplayWindow window) {
        if (liveWindows.remove(window)) {
            SDL_QuitSubSystem(SUBSYSTEMS);
        }
    }

}
