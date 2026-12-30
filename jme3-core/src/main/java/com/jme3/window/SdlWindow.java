package com.jme3.window;

import com.jme3.math.Vector2f;
import com.jme3.input.JoyInput;
import com.jme3.system.AppSettings;

/**
 * A window backed by an SDL window, as seen by the SDL input implementations.
 */
public interface SdlWindow {

    /**
     * Returns the {@code SDL_Window} handle.
     *
     * @return the handle, or 0 if the window is not created
     */
    long getWindowHandle();

    /**
     * Returns the SDL window ID, which identifies this window in SDL events.
     *
     * @return the window ID, or 0 if the window is not created
     */
    int getWindowId();

    /**
     * Returns the settings the window was created with.
     *
     * @return the settings, or null if the window has not been created yet
     */
    AppSettings getSettings();

    /**
     * Returns the joystick input of this window.
     *
     * @return the joystick input, or null if this window has no joystick input
     */
    JoyInput getJoyInput();

    /**
     * Returns the window's content scale.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the scale
     */
    Vector2f getWindowContentScale(Vector2f store);

    /**
     * Returns the factor that converts SDL mouse coordinates, which are in
     * window coordinates, to input coordinates. By default this is the
     * {@link #getWindowContentScale(Vector2f) content scale}.
     *
     * @param store A vector to store the result, or null for a new vector
     * @return the scale
     */
    default Vector2f getMouseInputScale(Vector2f store) {
        return getWindowContentScale(store);
    }

    /**
     * Registers a window size listener.
     *
     * @param listener listener
     */
    void registerWindowSizeListener(WindowSizeListener listener);

    /**
     * Removes a window size listener.
     *
     * @param listener listener
     */
    void removeWindowSizeListener(WindowSizeListener listener);

    /**
     * Returns true if the window exists, so that it can be used by inputs.
     *
     * @return true if the window handle is valid
     */
    default boolean isRenderable() {
        return getWindowHandle() != 0L;
    }

}
