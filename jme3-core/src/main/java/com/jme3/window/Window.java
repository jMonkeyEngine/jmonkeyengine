package com.jme3.window;

import com.jme3.camera.ViewPortArea;
import com.jme3.input.JoyInput;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.TouchInput;
import com.jme3.system.AppSettings;

/**
 * A native window driven by an update loop.
 *
 * <p>Only what the update loop needs is defined here. Implementations are
 * passive: they never start threads of their own. Every method must be called
 * from the same thread, which is the thread that runs the update loop.</p>
 */
public interface Window {

    /**
     * Creates the native window. Called by the update loop on startup and
     * again, after {@link #destroy()}, when the context restarts.
     *
     * @param settings the settings to create the window with
     * @throws IllegalStateException if the window is already created
     */
    void create(AppSettings settings);

    /**
     * Processes pending window events. Called once per frame.
     */
    void processEvents();

    /**
     * Prepares the window for rendering a frame. Called by the update loop
     * before the frame is rendered.
     *
     * <p>If this returns false, the update loop skips rendering this frame
     * and must not call {@link #endFrame()}. If it returns true, the update
     * loop must call {@link #endFrame()} once the frame is rendered, even if
     * rendering fails.</p>
     *
     * @return true if the frame can be rendered, false to skip it
     */
    default boolean beginFrame() {
        return true;
    }

    /**
     * Finishes a frame started by a successful {@link #beginFrame()}.
     */
    default void endFrame() {}

    /**
     * Returns true if the user has requested that this window be closed,
     * for example by clicking its close button. The update loop decides
     * whether to actually close.
     *
     * <p>Each request is reported once: this method clears the request, so
     * it returns false on later calls until the user requests a close again.
     * This way a close the update loop declines is not reported every frame.</p>
     *
     * @return true if a close was requested since the last call
     */
    boolean closeIfRequested();

    /**
     * Destroys the native window. Has no effect if the window is not created.
     */
    void destroy();

    /**
     * Adds a listener.
     *
     * @param listener listener
     */
    void addListener(WindowListener listener);

    /**
     * Returns the mouse input of this window. The same object is returned
     * across restarts, and is reconnected to the new window by {@link #create(AppSettings)}.
     *
     * @return the mouse input, or null if this window has no mouse input
     */
    MouseInput getMouseInput();

    /**
     * Returns the key input of this window. The same object is returned
     * across restarts, and is reconnected to the new window by {@link #create(AppSettings)}.
     *
     * @return the key input, or null if this window has no key input
     */
    KeyInput getKeyInput();

    /**
     * Returns the joystick input of this window.
     *
     * @return the joystick input, or null if this window has no joystick input
     */
    JoyInput getJoyInput();

    /**
     * Returns the touch input of this window.
     *
     * @return the touch input, or null if this window has no touch input
     */
    TouchInput getTouchInput();

    /**
     * Returns the width.
     *
     * @return width
     */
    int getWidth();

    /**
     * Returns the height.
     *
     * @return height
     */
    int getHeight();

    /**
     * Returns the width divided by the height.
     *
     * @return aspect ratio
     */
    default float getAspectRatio() {
        return (float)getWidth() / getHeight();
    }

    /**
     * Creates a viewport area covering the window.
     *
     * @return new area
     */
    default ViewPortArea createArea() {
        return new ViewPortArea(getWidth(), getHeight());
    }

}
