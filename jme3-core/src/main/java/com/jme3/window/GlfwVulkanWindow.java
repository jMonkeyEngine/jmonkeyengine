package com.jme3.window;

import com.jme3.system.AppSettings;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.surface.Surface;
import org.lwjgl.PointerBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.glfw.GLFW.glfwInit;
import static org.lwjgl.glfw.GLFW.glfwTerminate;
import static org.lwjgl.glfw.GLFWVulkan.glfwGetRequiredInstanceExtensions;
import static org.lwjgl.glfw.GLFWVulkan.glfwVulkanSupported;
import static org.lwjgl.system.MemoryUtil.memUTF8;

/**
 * A {@link GlfwDisplayWindow} that presents with Vulkan.
 *
 * <p>The window is given the {@link VulkanInstance} on construction, and owns
 * a {@link Surface} created with it while the window is created. The instance
 * must have the extensions from {@link #getRequiredInstanceExtensions()}
 * enabled, for example with {@link VulkanInstance.Builder#addGlfwExtensions()}.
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
public class GlfwVulkanWindow extends GlfwDisplayWindow implements VulkanWindow {

    private static final Logger LOGGER = Logger.getLogger(GlfwVulkanWindow.class.getName());

    private final VulkanInstance instance;
    private Surface surface;

    /**
     * @param instance the instance to create the window's surface with; it must
     *                 have the extensions from {@link #getRequiredInstanceExtensions()} enabled
     */
    public GlfwVulkanWindow(VulkanInstance instance) {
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
    protected void applyApiHints(AppSettings settings) {
        // GLFW is initialized at this point, which glfwVulkanSupported requires
        if (!glfwVulkanSupported()) {
            throw new UnsupportedOperationException("Vulkan is not supported: no Vulkan loader or compatible driver found.");
        }
        super.applyApiHints(settings);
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

    public VulkanInstance getInstance() {
        return instance;
    }

    /**
     * Returns the Vulkan instance extensions GLFW needs to create surfaces on
     * this platform. Can be called before any window is created, so the
     * instance can be created before the window: GLFW is then initialized
     * temporarily, which must happen on the main thread.
     *
     * @return the names of the required extensions
     * @throws UnsupportedOperationException if Vulkan is not supported
     */
    public static List<String> getRequiredInstanceExtensions() {
        return withGlfw(() -> {
            PointerBuffer extensions = glfwGetRequiredInstanceExtensions();
            if (extensions == null) {
                throw new UnsupportedOperationException("Vulkan is not supported: no Vulkan loader or compatible driver found.");
            }
            // copied, because GLFW owns the strings
            List<String> names = new ArrayList<>(extensions.limit());
            for (int i = 0; i < extensions.limit(); i++) {
                names.add(memUTF8(extensions.get(i)));
            }
            return names;
        });
    }

    /**
     * Runs a task that needs GLFW to be initialized, such as a Vulkan query,
     * so it can run before any window is created. If no GLFW window exists,
     * GLFW is initialized for the duration of the task, which must happen on
     * the main thread.
     *
     * @param task the task to run
     * @param <T> the result type
     * @return the result of the task
     */
    public static <T> T withGlfw(Supplier<T> task) {
        boolean temporary = !isGlfwInitialized();
        if (temporary && !glfwInit()) {
            throw new IllegalStateException("Unable to initialize GLFW.");
        }
        try {
            return task.get();
        } finally {
            if (temporary) {
                glfwTerminate();
            }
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
