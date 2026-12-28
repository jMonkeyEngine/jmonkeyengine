package com.jme3.opengl;

import com.jme3.system.AppSettings;
import com.jme3.window.SdlDisplayWindow;
import org.lwjgl.opengl.GL;

import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.sdl.SDLError.SDL_GetError;
import static org.lwjgl.sdl.SDLVideo.*;

/**
 * SDL window with an OpenGL context, made current on the thread that creates the window.
 * <p>
 * The newest core profile context the driver offers, from OpenGL 4.6 down to 3.3, is created;
 * if none is available and legacy contexts are allowed, an OpenGL 2.1 compatibility context.
 * The default framebuffer needs no depth or stencil, because OpenGL engines render to images
 * and copy them to it when presenting.
 * <p>
 * The context belongs to the native window, so it is lost when the window is destroyed: an
 * OpenGL engine must be destroyed before its window, and created again for a new one.
 */
public class SdlGlWindow extends SdlDisplayWindow implements GlWindow {

    private static final Logger LOGGER = Logger.getLogger(SdlGlWindow.class.getName());
    private static final int[][] CORE_VERSIONS = {{4, 6}, {4, 5}, {4, 4}, {4, 3}, {4, 2}, {4, 1}, {4, 0}, {3, 3}};

    private final boolean allowLegacy;
    private long context;

    /**
     * Creates a window that falls back to an OpenGL 2.1 context.
     */
    public SdlGlWindow() {
        this(true);
    }

    /**
     * Creates a window.
     *
     * @param allowLegacy whether to fall back to an OpenGL 2.1 context when the driver offers no
     *                    OpenGL 3.3 core profile context
     */
    public SdlGlWindow(boolean allowLegacy) {
        this.allowLegacy = allowLegacy;
    }

    @Override
    protected long applyApiHints(AppSettings settings) {
        SDL_GL_ResetAttributes();
        SDL_GL_SetAttribute(SDL_GL_DOUBLEBUFFER, 1);
        SDL_GL_SetAttribute(SDL_GL_DEPTH_SIZE, 0);
        SDL_GL_SetAttribute(SDL_GL_STENCIL_SIZE, 0);
        SDL_GL_SetAttribute(SDL_GL_FRAMEBUFFER_SRGB_CAPABLE, 1);
        return super.applyApiHints(settings) | SDL_WINDOW_OPENGL;
    }

    @Override
    protected void onCreate() {
        long window = getWindowHandle();
        for (int[] v : CORE_VERSIONS) {
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION, v[0]);
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_MINOR_VERSION, v[1]);
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_PROFILE_MASK, SDL_GL_CONTEXT_PROFILE_CORE);
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_FLAGS, SDL_GL_CONTEXT_FORWARD_COMPATIBLE_FLAG);
            context = SDL_GL_CreateContext(window);
            if (context != 0L) {
                break;
            }
        }
        if (context == 0L && allowLegacy) {
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION, 2);
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_MINOR_VERSION, 1);
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_PROFILE_MASK, SDL_GL_CONTEXT_PROFILE_COMPATIBILITY);
            SDL_GL_SetAttribute(SDL_GL_CONTEXT_FLAGS, 0);
            context = SDL_GL_CreateContext(window);
        }
        if (context == 0L) {
            throw new UnsupportedOperationException("Failed to create an OpenGL context: " + SDL_GetError());
        }
        if (!SDL_GL_MakeCurrent(window, context)) {
            throw new IllegalStateException("Failed to make the OpenGL context current: " + SDL_GetError());
        }
        GL.createCapabilities();
        if (!SDL_GL_SetSwapInterval(getSettings().isVSync() ? 1 : 0)) {
            LOGGER.log(Level.WARNING, "Failed to set the swap interval: {0}", SDL_GetError());
        }
    }

    @Override
    protected void onDestroy() {
        if (context != 0L) {
            GL.setCapabilities(null);
            SDL_GL_MakeCurrent(getWindowHandle(), 0L);
            SDL_GL_DestroyContext(context);
            context = 0L;
        }
    }

    @Override
    public void swapBuffers() {
        SDL_GL_SwapWindow(getWindowHandle());
    }

    @Override
    public long getContext() {
        return context;
    }

}
