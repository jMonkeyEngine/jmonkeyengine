/*
 * Copyright (c) 2009-2023 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.system;

import com.jme3.app.SystemTimer;
import com.jme3.input.JoyInput;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.TouchInput;

/**
 * Represents a rendering context within the engine.
 */
public interface JmeContext {
    /**
     * The type of context.
     */
    enum Type {
        /**
         * A display can represent a windowed or a fullscreen-exclusive display.
         * If windowed, the graphics are rendered to a new on-screen surface
         * enclosed in a window defined by the operating system. Implementations
         * are encouraged to not use AWT or Swing to create the OpenGL display
         * but rather use native operating system functions to set up a native
         * display with the windowing system.
         */
        Display,

        /**
         * A canvas type context makes a rendering surface available as an
         * AWT Canvas object that can be embedded in a Swing/AWT
         * frame. To retrieve the Canvas object, you should cast the context
         * to JmeCanvasContext.
         */
        Canvas,

        /**
         * An <code>OffscreenSurface</code> is a context that is not visible
         * by the user. The application can use the offscreen surface to do
         * General Purpose GPU computations or render a scene into a buffer
         * in order to save it as a screenshot, video or send through a network.
         */
        OffscreenSurface,

        /**
         * A <code>Headless</code> context is not visible and does not have
         * any drawable surface. The implementation does not provide any
         * display, input, or sound support.
         */
        Headless,
    }

    /**
     * Returns the context type.
     *
     * @return The type of the context.
     */
    Type getType();

    /**
     * Sets the settings.
     *
     * @param settings the display settings to use for the created context. If
     * the context has already been created, then <code>restart()</code> must be called
     * for the changes to be applied.
     */
    void setSettings(AppSettings settings);

    /**
     * Accesses the listener that receives events related to this context.
     *
     * @return the pre-existing instance
     */
    SystemListener getSystemListener();

    /**
     * Sets the listener that will receive events relating to context
     * creation, update, and destroy.
     *
     * @param listener the desired listener
     */
    void setSystemListener(SystemListener listener);

    /**
     * Returns the settings.
     *
     * @return The current display settings. Note that they might be
     * different from the ones set with setDisplaySettings() if the context
     * was restarted or the settings changed internally.
     */
    AppSettings getSettings();

    /**
     * Returns the mouse input.
     *
     * @return Mouse input implementation. May be null if not available.
     */
    MouseInput getMouseInput();

    /**
     * Returns the key input.
     *
     * @return Keyboard input implementation. May be null if not available.
     */
    KeyInput getKeyInput();

    /**
     * Returns the joystick input.
     *
     * @return Joystick input implementation. May be null if not available.
     */
    JoyInput getJoyInput();

    /**
     * Returns the touch input.
     *
     * @return Touch device input implementation. May be null if not available.
     */
    TouchInput getTouchInput();

    /**
     * Returns the timer.
     *
     * @return The timer for this context, or null if not created yet.
     */
    SystemTimer getTimer();

    /**
     * Sets the title of the display (if available). This does nothing
     * for fullscreen, headless, or canvas contexts.
     * @param title The new title of the display.
     */
    void setTitle(String title);

    /**
     * Tests whether the context is created.
     *
     * @return True if the context has been created but not yet destroyed.
     */
    boolean isCreated();

    /**
     * Sets whether frames are presented automatically after each update.
     *
     * @param enabled If enabled, the context will automatically flush
     * frames to the video card (swap buffers) after an update cycle.
     */
    void setAutoFlushFrames(boolean enabled);

    /**
     * Creates the context and makes it active.
     *
     * @param waitFor If true, will wait until context has initialized.
     */
    void create(boolean waitFor);

    /**
     * Destroys and then re-creates the context. This should be called after
     * the display settings have been changed.
     */
    void restart();

    /**
     * Destroys the context completely, making it inactive.
     *
     * @param waitFor If true, will wait until the context is destroyed fully.
     */
    void destroy(boolean waitFor);

    /**
     * Returns the height of the framebuffer.
     *
     * @return the height (in pixels)
     * @throws IllegalStateException for a headless or null context
     */
    int getFramebufferHeight();

    /**
     * Returns the width of the framebuffer.
     *
     * @return the width (in pixels)
     * @throws IllegalStateException for a headless or null context
     */
    int getFramebufferWidth();

    /**
     * Returns the screen X coordinate of the left edge of the content area.
     *
     * @return the screen X coordinate
     * @throws IllegalStateException for a headless or null context
     */
    int getWindowXPosition();

    /**
     * Returns the screen Y coordinate of the top edge of the content area.
     *
     * @return the screen Y coordinate
     * @throws IllegalStateException for a headless or null context
     */
    int getWindowYPosition();

    /**
     * This call will return a list of Monitors that glfwGetMonitors() returns and information about
     * the monitor, like width, height, and refresh rate.
     *
     * @return returns a list of monitors and their information.
     */
    Displays getDisplays();

    /**
     * Use this to get the positional number of the primary monitor from the glfwGetMonitors()
     * function call.
     *
     * @return the position of the value in the arraylist of the primary monitor.
     */
    int getPrimaryDisplay();
}
