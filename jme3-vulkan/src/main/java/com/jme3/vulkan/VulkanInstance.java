package com.jme3.vulkan;

import com.jme3.system.JmeVersion;
import com.jme3.util.AbstractNativeBuilder;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.util.IntEnum;
import com.jme3.vulkan.window.SdlVulkanWindow;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.Configuration;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.EXTDebugUtils;
import org.lwjgl.vulkan.VkApplicationInfo;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkInstanceCreateInfo;
import org.lwjgl.vulkan.VkLayerProperties;

import java.nio.IntBuffer;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Vulkan instance, created by its {@link Builder}. Everything created from the instance, such as
 * its devices, surfaces, and {@link VulkanLogger loggers}, is destroyed with it.
 */
public class VulkanInstance implements Destructable {

    /** Engine name reported to Vulkan. */
    public static final String ENGINE_NAME = "jMonkeyEngine";
    /** Name of the Khronos validation layer. */
    public static final String LUNARG_LAYER = "VK_LAYER_KHRONOS_validation";

    /** Thread stack size, in KiB, that Vulkan setup needs at least. */
    private static final int MIN_STACK_SIZE_KB = 256;

    static {
        // LWJGL's VkInstance enumerates every device's extensions on the thread's MemoryStack, which
        // overflows LWJGL's 64 KiB default with drivers exposing a few hundred extensions. The size
        // is read when MemoryStack is first used, so this only helps if Vulkan is set up first,
        // and is left alone if the application configured it.
        if (Configuration.STACK_SIZE.get() == null) {
            Configuration.STACK_SIZE.set(MIN_STACK_SIZE_KB);
        }
    }

    /**
     * Vulkan API versions.
     */
    public enum Version implements IntEnum<Version> {

        /**
         * Vulkan 1.0.
         */
        v10(VK_API_VERSION_1_0),
        /**
         * Vulkan 1.1.
         */
        v11(VK_API_VERSION_1_1),
        /**
         * Vulkan 1.2.
         */
        v12(VK_API_VERSION_1_2),
        /**
         * Vulkan 1.3.
         */
        v13(VK_API_VERSION_1_3),
        /**
         * Vulkan 1.4.
         */
        v14(VK_API_VERSION_1_4);

        private final int vk;

        Version(int vk) {
            this.vk = vk;
        }

        @Override
        public int getEnum() {
            return vk;
        }

    }

    private final Set<String> extensions = new HashSet<>();
    private final Set<String> layers = new HashSet<>();
    private ResourceLifecycle lifecycle;
    private VkInstance object;
    private String appName = "Unnamed App";
    private int appVersion = VK_MAKE_VERSION(0, 0, 0);
    private IntEnum<Version> apiVersion;
    private VulkanLogger logger;

    /**
     * Creates an instance that is not built yet.
     *
     * @param apiVersion Vulkan API version to request
     */
    protected VulkanInstance(IntEnum<Version> apiVersion) {
        this.apiVersion = apiVersion;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (other == null || getClass() != other.getClass()) return false;
        VulkanInstance that = (VulkanInstance) other;
        // instances that are not built yet have no handle to compare
        return object != null && that.object != null && object.address() == that.object.address();
    }

    @Override
    public int hashCode() {
        return object != null ? Long.hashCode(object.address()) : System.identityHashCode(this);
    }

    /**
     * @return lifecycle of the instance
     * @throws IllegalStateException if the instance is not built
     */
    @Override
    public ResourceLifecycle getLifecycle() {
        if (lifecycle == null) {
            throw new IllegalStateException("Instance is not built.");
        }
        return lifecycle;
    }

    /**
     * Creates a logger reporting the instance's debug messages.
     *
     * @param severity severities to report
     * @param type message types to report
     * @return new logger
     */
    public VulkanLogger createLogger(VulkanLogger.Severity severity, VulkanLogger.Type type) {
        return logger = new VulkanLogger(this, severity, type);
    }

    /**
     * Returns the instance handle.
     *
     * @return instance handle, or null if the instance is not built
     */
    public VkInstance getHandle() {
        return object;
    }

    /**
     * Returns the requested API version.
     *
     * @return API version
     */
    public IntEnum<Version> getApiVersion() {
        return apiVersion;
    }

    /**
     * Returns the extensions enabled, or to be enabled, on the instance.
     *
     * @return extension names
     */
    public Set<String> getExtensions() {
        return extensions;
    }

    /**
     * Returns the layers enabled, or to be enabled, on the instance.
     *
     * @return layer names
     */
    public Set<String> getLayers() {
        return layers;
    }

    /**
     * Creates a builder for this instance.
     *
     * @return new builder
     */
    public Builder build() {
        return new Builder();
    }

    /**
     * Creates and builds a Vulkan 1.0 instance.
     *
     * @param config configures the builder
     * @return built instance
     */
    public static VulkanInstance build(Consumer<Builder> config) {
        return build(Version.v10, config);
    }

    /**
     * Creates and builds an instance.
     *
     * @param apiVersion Vulkan API version to request
     * @param config configures the builder
     * @return built instance
     */
    public static VulkanInstance build(IntEnum<Version> apiVersion, Consumer<Builder> config) {
        Builder b = new VulkanInstance(apiVersion).new Builder();
        config.accept(b);
        return b.build();
    }

    /**
     * Builds the instance with the extensions, layers and application information set through it.
     */
    public class Builder extends AbstractNativeBuilder<VulkanInstance> {

        @Override
        protected VulkanInstance construct() {
            if (object != null) {
                throw new IllegalStateException("Instance is already built.");
            }
            String[] ver = JmeVersion.VERSION_NUMBER.split("\\.", 3);
            VkApplicationInfo info = VkApplicationInfo.calloc(stack)
                    .apiVersion(apiVersion.getEnum())
                    .pEngineName(stack.UTF8(ENGINE_NAME))
                    .engineVersion(VK_MAKE_VERSION(
                            Integer.parseInt(ver[0]),
                            Integer.parseInt(ver[1]),
                            Integer.parseInt(ver[2])))
                    .pApplicationName(stack.UTF8(appName))
                    .applicationVersion(appVersion);
            VkInstanceCreateInfo create = VkInstanceCreateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO)
                    .pApplicationInfo(info);
            if (!extensions.isEmpty()) {
                PointerBuffer exts = stack.mallocPointer(extensions.size());
                for (String e : extensions) {
                    exts.put(stack.UTF8(e));
                }
                create.ppEnabledExtensionNames(exts.flip());
            }
            if (!layers.isEmpty()) {
                PointerBuffer lyrs = stack.mallocPointer(layers.size());
                for (String l : layers) {
                    lyrs.put(stack.UTF8(l));
                }
                create.ppEnabledLayerNames(lyrs.flip());
            }
            PointerBuffer ptr = stack.mallocPointer(1);
            check(vkCreateInstance(create, null, ptr), "Failed to create instance.");
            VkInstance handle = new VkInstance(ptr.get(0), create);
            object = handle;
            // the destroyer must not reference the instance, or the leak backstop could never see it
            lifecycle = new ResourceLifecycle(VulkanInstance.this, () -> vkDestroyInstance(handle, null));
            return VulkanInstance.this;
        }

        /**
         * Sets the application name reported to Vulkan.
         *
         * @param name application name
         */
        public void setApplicationName(String name) {
            VulkanInstance.this.appName = name;
        }

        /**
         * Sets the application version reported to Vulkan.
         *
         * @param major major version
         * @param minor minor version
         * @param patch patch version
         */
        public void setApplicationVersion(int major, int minor, int patch) {
            VulkanInstance.this.appVersion = VK_MAKE_VERSION(major, minor, patch);
        }

        /**
         * Sets the API version to request.
         *
         * @param version API version
         */
        public void setApiVersion(IntEnum<Version> version) {
            VulkanInstance.this.apiVersion = version;
        }

        /**
         * Adds the instance extensions SDL needs to create window surfaces.
         */
        public void addSdlExtensions() {
            extensions.addAll(SdlVulkanWindow.getRequiredInstanceExtensions());
        }

        /**
         * Adds the debug utils extension, which loggers need.
         */
        public void addDebugExtension() {
            extensions.add(EXTDebugUtils.VK_EXT_DEBUG_UTILS_EXTENSION_NAME);
        }

        /**
         * Enables the Khronos validation layer if it is installed. Otherwise logs a warning and
         * continues without it, since validation is a development aid.
         */
        public void addLunarGLayer() {
            if (isLayerAvailable(LUNARG_LAYER)) {
                layers.add(LUNARG_LAYER);
            } else {
                Logger.getLogger(VulkanInstance.class.getName()).log(Level.WARNING,
                        LUNARG_LAYER + " is not installed; continuing without validation.");
            }
        }

        /**
         * Tests whether a layer is installed.
         *
         * @param layer name of the layer
         * @return true if the layer is installed, so it can be enabled
         */
        public boolean isLayerAvailable(String layer) {
            // own frame, so the properties are freed before the builder's stack is needed again
            try (MemoryStack frame = stack.push()) {
                IntBuffer count = frame.mallocInt(1);
                check(vkEnumerateInstanceLayerProperties(count, null), "Failed to count instance layers.");
                VkLayerProperties.Buffer props = VkLayerProperties.malloc(count.get(0), frame);
                check(vkEnumerateInstanceLayerProperties(count, props), "Failed to enumerate instance layers.");
                for (VkLayerProperties p : props) {
                    if (p.layerNameString().equals(layer)) {
                        return true;
                    }
                }
                return false;
            }
        }

        /**
         * Adds an instance extension.
         *
         * @param ext extension name
         */
        public void addExtension(String ext) {
            extensions.add(ext);
        }

        /**
         * Adds a layer.
         *
         * @param layer layer name
         */
        public void addLayer(String layer) {
            layers.add(layer);
        }

    }

}
