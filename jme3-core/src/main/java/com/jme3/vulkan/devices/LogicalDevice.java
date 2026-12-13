package com.jme3.vulkan.devices;

import com.jme3.util.AbstractNativeBuilder;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.VulkanInstance;
import com.jme3.vulkan.util.PNextChain;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.Struct;
import org.lwjgl.vulkan.*;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.stream.Collectors;

import static com.jme3.vulkan.VulkanUtils.*;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan logical device, created by its {@link Builder} on the most suitable physical device.
 * The device is destroyed with its instance or its physical device, and everything created
 * from it is destroyed with it.
 *
 * @param <T> type of the physical device
 */
public class LogicalDevice <T extends PhysicalDevice> implements Destructable {

    private final VulkanInstance instance;
    private final Set<String> enabledExtensions = new HashSet<>();
    private ResourceLifecycle lifecycle;
    private VkDevice object;
    private PNextChain enabledFeatures;
    private T physical;

    protected LogicalDevice(VulkanInstance instance) {
        this.instance = instance;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LogicalDevice<?> that = (LogicalDevice<?>) o;
        // devices that are not built yet have no handle to compare
        return instance == that.instance && object != null && that.object != null
                && object.address() == that.object.address();
    }

    @Override
    public int hashCode() {
        return object != null ? Objects.hash(instance, object.address()) : System.identityHashCode(this);
    }

    /**
     * @return lifecycle of the device
     * @throws IllegalStateException if the device is not built
     */
    @Override
    public ResourceLifecycle getLifecycle() {
        if (lifecycle == null) {
            throw new IllegalStateException("Device is not built.");
        }
        return lifecycle;
    }

    /**
     * @return device handle, or null if the device is not built
     */
    public VkDevice getHandle() {
        return object;
    }

    public void waitIdle() {
        vkDeviceWaitIdle(object);
    }

    public VulkanInstance getInstance() {
        return instance;
    }

    public T getPhysicalDevice() {
        return physical;
    }

    public VkPhysicalDeviceProperties getPhysicalProperties() {
        return physical.getProperties();
    }

    public VkPhysicalDeviceLimits getPhysicalLimits() {
        return physical.getProperties().limits();
    }

    public Set<String> getEnabledExtensions() {
        return Collections.unmodifiableSet(enabledExtensions);
    }

    public PNextChain getEnabledFeatures() {
        return enabledFeatures.getReadOnly();
    }

    public static <T extends PhysicalDevice> LogicalDevice<T> build(VulkanInstance instance, Function<Long, T> deviceFactory, Consumer<LogicalDevice<T>.Builder> config) {
        LogicalDevice<T>.Builder b = new LogicalDevice<T>(instance).new Builder(deviceFactory);
        config.accept(b);
        return b.build();
    }

    public class Builder extends AbstractNativeBuilder<LogicalDevice<T>> {

        private final Function<Long, T> deviceFactory;
        private final Set<DeviceExtension> extensions = new HashSet<>();
        private final PNextChain featureChain = new PNextChain();
        private final Collection<DeviceFeature> features = new ArrayList<>();
        private final Collection<DeviceFilter> filters = new ArrayList<>();
        private boolean enableAllFeatures = false;

        public Builder(Function<Long, T> deviceFactory) {
            this.deviceFactory = deviceFactory;
        }

        @Override
        protected LogicalDevice<T> construct() {
            if (object != null) {
                throw new IllegalStateException("Device is already built.");
            }
            featureChain.add(p -> VkPhysicalDeviceFeatures2.calloc().sType$Default().pNext(p));
            findSuitablePhysicalDevice();
            VkDeviceCreateInfo create = VkDeviceCreateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO)
                    .pQueueCreateInfos(physical.createQueueFamilyInfo(stack));
            if (instance.getApiVersion().is(VulkanInstance.Version.v10)) {
                // Vulkan 1.0 only accepts core features, through pEnabledFeatures
                physical.getFeatures(featureChain.get(VkPhysicalDeviceFeatures2.class).features());
                enabledFeatures = new PNextChain();
                VkPhysicalDeviceFeatures2 f2 = enabledFeatures.add(p -> VkPhysicalDeviceFeatures2.calloc().sType$Default().pNext(p));
                if (enableAllFeatures) {
                    physical.getFeatures(f2.features());
                } else {
                    enableSupportedFeatures();
                }
                featureChain.free();
                create.pEnabledFeatures(f2.features());
            } else {
                physical.getFeatures(featureChain.get(VkPhysicalDeviceFeatures2.class));
                if (enableAllFeatures) {
                    enabledFeatures = featureChain;
                } else {
                    enabledFeatures = featureChain.copyStructure();
                    enableSupportedFeatures();
                    featureChain.free();
                }
                create.pNext(enabledFeatures.get(VkPhysicalDeviceFeatures2.class));
            }
            // optional extensions the chosen device does not support must not be enabled
            Set<String> supportedExts = getExtensionNames(physical);
            for (DeviceExtension e : extensions) {
                if (supportedExts.contains(e.getName())) {
                    enabledExtensions.add(e.getName());
                }
            }
            if (!enabledExtensions.isEmpty()) {
                PointerBuffer exts = stack.mallocPointer(enabledExtensions.size());
                for (String e : enabledExtensions) {
                    exts.put(stack.UTF8(e));
                }
                create.ppEnabledExtensionNames(exts.flip());
            }
            Set<String> layers = physical.getInstance().getLayers();
            if (!layers.isEmpty()) {
                PointerBuffer lyrs = stack.mallocPointer(layers.size());
                for (String l : layers) {
                    lyrs.put(stack.UTF8(l));
                }
                create.ppEnabledLayerNames(lyrs.flip());
            }
            PointerBuffer ptr = stack.mallocPointer(1);
            int result = vkCreateDevice(physical.getHandle(), create, null, ptr);
            if (result != VK_SUCCESS) {
                enabledFeatures.free();
                enabledFeatures = null;
                check(result, "Failed to create logical device.");
            }
            VkDevice handle = new VkDevice(ptr.get(0), physical.getHandle(), create);
            PNextChain features = enabledFeatures;
            object = handle;
            // the destroyer must not reference the device, or the leak backstop could never see it
            lifecycle = new ResourceLifecycle(LogicalDevice.this, () -> {
                vkDestroyDevice(handle, null);
                features.free();
            });
            instance.getLifecycle().addDependent(lifecycle);
            physical.getLifecycle().addDependent(lifecycle);
            physical.createQueues(LogicalDevice.this);
            return LogicalDevice.this;
        }

        private void findSuitablePhysicalDevice() {
            PointerBuffer devicePtrs = enumerateBuffer(stack, stack::mallocPointer, (count, buffer) -> check(
                    vkEnumeratePhysicalDevices(instance.getHandle(), count, buffer),
                    "Failed to enumerate physical devices."));
            physical = null;
            List<T> candidates = new ArrayList<>();
            float topWeight = Float.NEGATIVE_INFINITY;
            deviceLoop: for (T device : iteratePointers(devicePtrs, deviceFactory::apply)) {
                candidates.add(device);
                if (!device.populateQueueFamilyIndices()) {
                    continue;
                }
                float deviceWeight = 0f;
                if (!featureChain.isEmpty()) {
                    if (instance.getApiVersion().is(VulkanInstance.Version.v10)) {
                        device.getFeatures(featureChain.get(VkPhysicalDeviceFeatures2.class).features());
                    } else {
                        device.getFeatures(featureChain.get(VkPhysicalDeviceFeatures2.class));
                    }
                    for (DeviceFeature f : features) {
                        Float weight = f.evaluateSupport(featureChain);
                        if (weight == null) {
                            continue deviceLoop;
                        }
                        deviceWeight += weight;
                    }
                }
                for (DeviceFilter f : filters) {
                    Float weight = f.evaluateDevice(device);
                    if (weight == null) {
                        continue deviceLoop;
                    }
                    deviceWeight += weight;
                }
                if (!extensions.isEmpty()) {
                    Set<String> deviceExts = getExtensionNames(device);
                    for (DeviceExtension e : extensions) {
                        Float weight = e.evaluate(deviceExts);
                        if (weight == null) {
                            continue deviceLoop;
                        }
                        deviceWeight += weight;
                    }
                }
                if (deviceWeight > topWeight) {
                    physical = device;
                    topWeight = deviceWeight;
                }
            }
            // the properties queried from the devices not chosen are no longer needed
            for (T device : candidates) {
                if (device != physical) {
                    device.destroy();
                }
            }
            if (physical == null) {
                throw new IllegalStateException("Failed to find a suitable physical vulkan device.");
            }
        }

        /**
         * Enables each requested feature the chosen device supports in {@link #enabledFeatures},
         * judged by the device's features queried into {@link #featureChain}.
         */
        private void enableSupportedFeatures() {
            for (DeviceFeature f : features) {
                if (f.isSupported(featureChain)) {
                    f.enableFeature(enabledFeatures);
                }
            }
        }

        private Set<String> getExtensionNames(T device) {
            return device.getExtensionProperties().stream()
                    .map(VkExtensionProperties::extensionNameString)
                    .collect(Collectors.toCollection(HashSet::new));
        }

        public void addExtension(DeviceExtension extension) {
            extensions.add(extension);
        }

        public void addCriticalExtension(String name) {
            addExtension(DeviceExtension.critical(name));
        }

        public void addOptionalExtension(String name, float successWeight) {
            addExtension(DeviceExtension.optional(name, successWeight));
        }

        public void addFeatureContainer(LongFunction<Struct> generator) {
            featureChain.add(generator);
        }

        public void addFeature(DeviceFeature feature) {
            features.add(feature);
        }

        public void addFilter(DeviceFilter filter) {
            filters.add(filter);
        }

        public void setEnableAllFeatures(boolean enableAllFeatures) {
            this.enableAllFeatures = enableAllFeatures;
        }

    }

}
