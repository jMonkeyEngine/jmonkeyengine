package com.jme3.vulkan.window;

import com.jme3.system.AppSettings;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.window.surface.Surface;
import com.jme3.vulkan.window.VulkanWindow;
import com.jme3.window.SdlDisplayWindow;
import com.jme3.window.WindowListener;
import org.lwjgl.PointerBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.sdl.SDLError.SDL_GetError;
import static org.lwjgl.sdl.SDLInit.SDL_INIT_VIDEO;
import static org.lwjgl.sdl.SDLInit.SDL_InitSubSystem;
import static org.lwjgl.sdl.SDLInit.SDL_QuitSubSystem;
import static org.lwjgl.sdl.SDLVideo.SDL_WINDOW_VULKAN;
import static org.lwjgl.sdl.SDLVulkan.SDL_Vulkan_GetInstanceExtensions;
import static org.lwjgl.sdl.SDLVulkan.SDL_Vulkan_LoadLibrary;
import static org.lwjgl.sdl.SDLVulkan.SDL_Vulkan_UnloadLibrary;
import static org.lwjgl.system.MemoryUtil.memUTF8;

/**
 * A {@link SdlDisplayWindow} that presents with Vulkan.
 *
 * <p>The window is given the {@link VulkanInstance} on construction, and owns
 * a {@link Surface} created with it while the window is created. The instance
 * must have the extensions from {@link #getRequiredInstanceExtensions()}
 * enabled, for example with {@link VulkanInstance.Builder#addSdlExtensions()}.
 * The window does not own the instance.</p>
 *
 * <p>{@link WindowListener#windowCreated()} is called once the surface
 * exists, so a swapchain can be created on {@link #getSurface()} there.</p>
 *
 * <p>A surface must be destroyed before its window. When the window is
 * destroyed, including on a restart, {@link WindowListener#windowDestroying()}
 * is called, then the surface is destroyed, which cascades to everything
 * created on it, such as the swapchain. Because {@link ResourceLifecycle}
 * defers destruction, the window flushes it before destroying the native
 * window, so listeners must make sure the device no longer uses the surface
 * before {@code windowDestroying()} returns, for example by waiting for the
 * device to be idle. On a restart, a new surface is created once the new
 * window exists.</p>
 *
 * <p>The instance may be destroyed before the window: its surface is then
 * destroyed along with it when the window is destroyed. The window cannot be
 * created again after that.</p>
 */
public class SdlVulkanWindow extends SdlDisplayWindow implements VulkanWindow {

    private static final Logger LOGGER = Logger.getLogger(SdlVulkanWindow.class.getName());

    private final VulkanInstance instance;
    private Surface surface;

    /**
     * Creates a window.
     *
     * @param instance the instance to create the window's surface with; it must
     *                 have the extensions from {@link #getRequiredInstanceExtensions()} enabled
     */
    public SdlVulkanWindow(VulkanInstance instance) {
        this.instance = instance;
    }

    @Override
    public void create(AppSettings settings) {
        if (instance.getLifecycle().isDestroying()) {
            throw new IllegalStateException("Vulkan instance is destroyed.");
        }
        super.create(settings);
    }

    @Override
    protected void onCreate() {
        surface = new Surface(instance, getWindowHandle());
    }

    @Override
    protected void onDestroy() {
        destroySurface();
    }

    @Override
    protected long applyApiHints(AppSettings settings) {
        // SDL is initialized at this point. Creating a Vulkan window loads the
        // Vulkan loader, but checking first gives a clearer error.
        if (!SDL_Vulkan_LoadLibrary((CharSequence) null)) {
            throw new UnsupportedOperationException("Vulkan is not supported: " + SDL_GetError());
        }
        SDL_Vulkan_UnloadLibrary();
        return super.applyApiHints(settings) | SDL_WINDOW_VULKAN;
    }

    /**
     * Returns the Vulkan surface of this window.
     *
     * @return the surface, or null while the window is not created
     */
    @Override
    public Surface getSurface() {
        return surface;
    }

    /**
     * Returns the instance the window's surface is created with.
     *
     * @return Vulkan instance
     */
    public VulkanInstance getInstance() {
        return instance;
    }

    /**
     * Returns the Vulkan instance extensions SDL needs to create surfaces on
     * this platform. Can be called before any window is created, so the
     * instance can be created before the window: SDL is then initialized
     * temporarily, which must happen on the main thread.
     *
     * @return the names of the required extensions
     * @throws UnsupportedOperationException if Vulkan is not supported
     */
    public static List<String> getRequiredInstanceExtensions() {
        return withSdl(() -> {
            PointerBuffer extensions = SDL_Vulkan_GetInstanceExtensions();
            if (extensions == null) {
                throw new UnsupportedOperationException("Vulkan is not supported: " + SDL_GetError());
            }
            // copied, because SDL owns the strings
            List<String> names = new ArrayList<>(extensions.limit());
            for (int i = 0; i < extensions.limit(); i++) {
                names.add(memUTF8(extensions.get(i)));
            }
            return names;
        });
    }

    /**
     * Runs a task that needs the SDL video subsystem and the Vulkan loader,
     * such as a Vulkan query, so it can run before any window is created.
     * Both are reference counted by SDL, so they are loaded for the duration
     * of the task and stay loaded afterwards if a window uses them. This must
     * happen on the main thread.
     *
     * @param task the task to run
     * @param <T> the result type
     * @return the result of the task
     * @throws UnsupportedOperationException if Vulkan is not supported
     */
    public static <T> T withSdl(Supplier<T> task) {
        if (!SDL_InitSubSystem(SDL_INIT_VIDEO)) {
            throw new IllegalStateException("Unable to initialize SDL: " + SDL_GetError());
        }
        try {
            if (!SDL_Vulkan_LoadLibrary((CharSequence) null)) {
                throw new UnsupportedOperationException("Vulkan is not supported: " + SDL_GetError());
            }
            try {
                return task.get();
            } finally {
                SDL_Vulkan_UnloadLibrary();
            }
        } finally {
            SDL_QuitSubSystem(SDL_INIT_VIDEO);
        }
    }

    private void destroySurface() {
        if (surface == null) {
            return;
        }
        Surface s = surface;
        surface = null;
        s.destroy();
        // destruction is deferred, but the surface must be gone before the window is
        ResourceLifecycle.flush();
        if (!s.getLifecycle().isDestroyed()) {
            LOGGER.log(Level.SEVERE, "Vulkan surface could not be destroyed before its window, "
                    + "because the device is still using it or a resource created on it.");
        }
    }

}
