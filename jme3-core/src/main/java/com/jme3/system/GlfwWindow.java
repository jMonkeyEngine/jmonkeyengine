package com.jme3.system;

import com.jme3.math.Vector2f;

public interface GlfwWindow {

    long getWindowHandle();

    Vector2f getWindowContentScale(Vector2f store);

    void registerWindowSizeListener(WindowSizeListener listener);

    void removeWindowSizeListener(WindowSizeListener listener);

    /**
     * Returns true if the window exists, so that callbacks can be set on it.
     *
     * @return true if the window handle is valid
     */
    default boolean isRenderable() {
        return getWindowHandle() != 0L;
    }

}
