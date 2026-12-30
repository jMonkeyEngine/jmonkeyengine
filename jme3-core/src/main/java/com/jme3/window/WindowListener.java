package com.jme3.window;

/**
 * Receives events of a {@link Window}.
 */
public interface WindowListener {

    /**
     * Called after the window is created, including after a restart. The
     * window and everything it owns are usable at this point.
     */
    void windowCreated();

    /**
     * Called before the window is destroyed, including before a restart. The
     * window and everything it owns are still usable at this point.
     */
    void windowDestroying();

    /**
     * Called when the window is resized.
     *
     * @param width new width
     * @param height new height
     */
    void reshape(int width, int height);

    /**
     * Called when the window's content scale changes.
     *
     * @param xScale horizontal scale
     * @param yScale vertical scale
     */
    void rescale(float xScale, float yScale);

    /**
     * Called when the window gains focus.
     */
    void gainFocus();

    /**
     * Called when the window loses focus.
     */
    void loseFocus();

    /**
     * Called when the window reports an error.
     *
     * @param t error
     */
    void handleWindowError(Throwable t);

}
