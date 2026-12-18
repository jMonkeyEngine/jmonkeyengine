/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.system.lwjglx;

import com.jme3.system.AppSettings;
import com.jme3.system.JmeSystem;

import java.util.concurrent.atomic.AtomicBoolean;

import org.lwjgl.system.Platform;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.system.Platform.*;

/**
 * Class <code>wjglxDefaultGLPlatform</code> used to create a drawing platform.
 * @author wil
 */
public final class LwjglxDefaultGLPlatform {

    /**
     * A flag indicating that the GL API has been initialized or loaded.
     */
    private static final AtomicBoolean CHECK_GL_INITAPI = new AtomicBoolean(false);

    /**
     * Detects if you are in a Wayland session.
     *
     * @deprecated Use {@link com.jme3.system.JmeSystem#isWaylandSession() }
     *
     * @return boolean
     */
    @Deprecated
    public static boolean isWayland() {
        Platform platform = Platform.get();
        if (platform == LINUX || platform == FREEBSD) {
            // The following matches the test GLFW does to enable the Wayland backend.
            if ("wayland".equals(System.getenv("XDG_SESSION_TYPE")) && System.getenv("WAYLAND_DISPLAY") != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the value of the indicator signaling the load status of the GL
     * API.
     *
     * @see #CHECK_GL_INITAPI
     *
     * @return boolean
     */
    public static boolean isGLInitAPI() {
        return CHECK_GL_INITAPI.get();
    }
    
    /**
     * Returns the pointer to a {@code Display*} that uses X11.
     *
     * @param platform the AWT/GL platform
     * @return Display
     */
    public static long getX11Display(LwjglxGLPlatform platform) {
        if (platform == null) {
            return NULL;
        }
        if (platform instanceof X11GLPlatform) {
            return ((X11GLPlatform) platform).getDisplay();
        }
        return NULL;
    }

    /**
     * Returns a drawing platform based on the platform it is running on.
     *
     * @param settings AppSettings
     *
     * @return LwjglxGLPlatform
     *
     * @throws UnsupportedOperationException throws exception if platform is not
     *                                       supported
     */
    public static LwjglxGLPlatform createLwjglxGLPlatform(AppSettings settings) throws UnsupportedOperationException {
        return createLwjglxGLPlatform(settings.isX11PlatformPreferred());
    }

    /**
     * Creates the platform of the operating system.
     *
     * @param x11PlatformPreferred true to use X11 rather than Wayland in Wayland sessions
     * @return LwjglxGLPlatform
     * @throws UnsupportedOperationException if the platform is not supported
     */
    public static LwjglxGLPlatform createLwjglxGLPlatform(boolean x11PlatformPreferred) throws UnsupportedOperationException {
        CHECK_GL_INITAPI.set(true);
        switch (Platform.get()) {
            case WINDOWS:
                return new Win32GLPlatform();
            case FREEBSD:
            case LINUX:
                return JmeSystem.isWaylandSession() && !x11PlatformPreferred
                        ? new WaylandGLPlatform()
                        : new X11GLPlatform();
            case MACOSX:
                return new MacOSXGLPlatform();
            default:
                throw new UnsupportedOperationException("Platform " + Platform.get() + " not yet supported");
        }
    }
    
    /**
     * private constructor.
     */
    private LwjglxDefaultGLPlatform() {}
}
