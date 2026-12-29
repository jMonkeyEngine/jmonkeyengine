package com.jme3.opengl;

import com.jme3.window.Window;

/**
 * Window with an OpenGL context, which OpenGL engines present to.
 */
public interface GlWindow extends Window {

    /**
     * Shows the frame drawn to the default framebuffer.
     */
    void swapBuffers();

    /**
     * Returns the framebuffer width.
     *
     * @return width of the default framebuffer in pixels
     */
    int getFramebufferWidth();

    /**
     * Returns the framebuffer height.
     *
     * @return height of the default framebuffer in pixels
     */
    int getFramebufferHeight();

    /**
     * Returns the context handle.
     *
     * @return native handle of the OpenGL context, or 0 while the window is not created
     */
    long getContext();

}
