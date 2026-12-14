package com.jme3.vulkan;

import com.jme3.util.destruction.Destructable;
import java.util.logging.Logger;
import java.util.logging.Level;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDebugUtilsMessengerCallbackDataEXT;
import org.lwjgl.vulkan.VkDebugUtilsMessengerCallbackEXT;
import org.lwjgl.vulkan.VkDebugUtilsMessengerCreateInfoEXT;
import org.lwjgl.vulkan.VkInstance;

import static com.jme3.vulkan.VulkanUtils.getLong;
import static com.jme3.vulkan.VulkanUtils.verifyExtensionMethod;
import static org.lwjgl.vulkan.EXTDebugUtils.*;
import static org.lwjgl.vulkan.VK10.VK_FALSE;

/**
 * Debug messenger reporting validation and other messages from a {@link VulkanInstance}. Error
 * messages are thrown as exceptions; others are printed. The messenger lives until it or its
 * instance is destroyed.
 */
public class VulkanLogger implements Destructable {

    public enum Severity implements Flag<Severity> {

        Error(VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT),
        Warning(VK_DEBUG_UTILS_MESSAGE_SEVERITY_WARNING_BIT_EXT),
        Info(VK_DEBUG_UTILS_MESSAGE_SEVERITY_INFO_BIT_EXT),
        Verbose(VK_DEBUG_UTILS_MESSAGE_SEVERITY_VERBOSE_BIT_EXT),
        All(VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT
            | VK_DEBUG_UTILS_MESSAGE_SEVERITY_WARNING_BIT_EXT
            | VK_DEBUG_UTILS_MESSAGE_SEVERITY_INFO_BIT_EXT
            | VK_DEBUG_UTILS_MESSAGE_SEVERITY_VERBOSE_BIT_EXT);

        private final int bits;

        Severity(int bits) {
            this.bits = bits;
        }

        @Override
        public int bits() {
            return bits;
        }

        public static Severity getEnum(int vulkanFlag) {
            for (Severity s : Severity.values()) {
                if (s.bits == vulkanFlag) return s;
            }
            throw new UnsupportedOperationException("Unrecognized severity flag: " + vulkanFlag);
        }

    }

    public enum Type implements Flag<Type> {

        General(VK_DEBUG_UTILS_MESSAGE_TYPE_GENERAL_BIT_EXT),
        Validation(VK_DEBUG_UTILS_MESSAGE_TYPE_VALIDATION_BIT_EXT),
        Performance(VK_DEBUG_UTILS_MESSAGE_TYPE_PERFORMANCE_BIT_EXT),
        All(VK_DEBUG_UTILS_MESSAGE_TYPE_GENERAL_BIT_EXT
            | VK_DEBUG_UTILS_MESSAGE_TYPE_VALIDATION_BIT_EXT
            | VK_DEBUG_UTILS_MESSAGE_TYPE_PERFORMANCE_BIT_EXT);

        private final int bits;

        Type(int bits) {
            this.bits = bits;
        }

        @Override
        public int bits() {
            return bits;
        }

    }

    private static final Logger LOGGER = Logger.getLogger(VulkanLogger.class.getName());

    private final VulkanInstance instance;
    // static, so the callback does not keep the logger reachable from the lifecycle's destroyer
    private final VkDebugUtilsMessengerCallbackEXT callback = VkDebugUtilsMessengerCallbackEXT.create(VulkanLogger::message);
    /**
     * {@code VkDebugUtilsMessengerEXT} handle.
     */
    private final long object;
    private final ResourceLifecycle lifecycle;

    public VulkanLogger(VulkanInstance instance, Flag<Severity> severity, Flag<Type> type) {
        this.instance = instance;
        VkInstance instanceHandle = instance.getHandle();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDebugUtilsMessengerCreateInfoEXT create = VkDebugUtilsMessengerCreateInfoEXT.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CREATE_INFO_EXT)
                    .messageSeverity(severity.bits())
                    .messageType(type.bits())
                    .pfnUserCallback(callback);
            verifyExtensionMethod(instanceHandle, "vkCreateDebugUtilsMessengerEXT");
            object = getLong(stack, ptr -> vkCreateDebugUtilsMessengerEXT(instanceHandle, create, null, ptr));
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        long handle = object;
        VkDebugUtilsMessengerCallbackEXT cb = callback;
        lifecycle = new ResourceLifecycle(this, () -> {
            verifyExtensionMethod(instanceHandle, "vkDestroyDebugUtilsMessengerEXT");
            vkDestroyDebugUtilsMessengerEXT(instanceHandle, handle, null);
            cb.close();
        });
        instance.getLifecycle().addDependent(lifecycle);
    }

    private static int message(int messageSeverity, int messageTypes, long pCallbackData, long pUserData) {
        VkDebugUtilsMessengerCallbackDataEXT data = VkDebugUtilsMessengerCallbackDataEXT.create(pCallbackData);
        Severity severity = Severity.getEnum(messageSeverity);
        if (severity == Severity.Error) {
            // never thrown: an exception escaping this native callback leaves its return value
            // undefined, and a layer that reads it as VK_TRUE aborts the call being validated
            // (e.g. vkCreateDevice fails with "Failed to create device chain")
            LOGGER.log(Level.SEVERE, data.pMessageString(), new Throwable("Vulkan validation error"));
        } else {
            System.err.println(severity.name() + "  " + data.pMessageString());
        }
        return VK_FALSE; // always return false, true is only really used for testing validation layers
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * @return {@code VkDebugUtilsMessengerEXT} handle
     */
    public long getHandle() {
        return object;
    }

    public VulkanInstance getInstance() {
        return instance;
    }

}
