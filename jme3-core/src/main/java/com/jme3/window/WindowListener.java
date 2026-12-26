package com.jme3.window;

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

    void reshape(int width, int height);

    void rescale(float xScale, float yScale);

    void gainFocus();

    void loseFocus();

    void handleWindowError(Throwable t);

}
