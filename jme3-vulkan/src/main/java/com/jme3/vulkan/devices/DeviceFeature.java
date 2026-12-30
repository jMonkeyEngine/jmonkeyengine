package com.jme3.vulkan.devices;

import com.jme3.vulkan.util.PNextChain;
import org.lwjgl.vulkan.*;

/**
 * Feature a {@link LogicalDevice} can request. A feature weighs physical devices by whether they
 * support it, and is enabled on the chosen device if supported. The factory methods take a weight:
 * devices supporting the feature gain that weight, and a null weight makes the feature required,
 * rejecting devices without it.
 */
public interface DeviceFeature {

    /**
     * Enables the feature in a feature chain.
     *
     * @param features features to enable on the device
     */
    void enableFeature(PNextChain features);

    /**
     * Weighs a device by its support of the feature.
     *
     * @param features features the device supports
     * @return weight to add, or null to reject the device
     */
    Float evaluateSupport(PNextChain features);

    /**
     * Tests whether a device supports the feature.
     *
     * @param features features a device supports
     * @return true if the device supports this feature, so it can be enabled
     */
    boolean isSupported(PNextChain features);

    /**
     * Sampler anisotropy.
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature anisotropy(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceFeatures2.class, f -> f.features().samplerAnisotropy(true));
            }
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                return features.get(VkPhysicalDeviceFeatures2.class, false, f -> f.features().samplerAnisotropy());
            }
        };
    }

    /**
     * Null descriptors (VK_EXT_robustness2).
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature nullDescriptor(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceRobustness2FeaturesEXT.class, f -> f.nullDescriptor(true));
            }
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                return features.get(VkPhysicalDeviceRobustness2FeaturesEXT.class, false,
                        VkPhysicalDeviceRobustness2FeaturesEXT::nullDescriptor);
            }
        };
    }

    /**
     * Dynamic rendering.
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature dynamicRendering(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                return features.get(VkPhysicalDeviceDynamicRenderingFeatures.class, false,
                        VkPhysicalDeviceDynamicRenderingFeatures::dynamicRendering);
            }
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceDynamicRenderingFeatures.class,
                        f -> f.dynamicRendering(true));
            }
        };
    }

    /**
     * Buffer device addresses.
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature bufferAddressing(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                // the core (KHR) struct, matching VK_KHR_buffer_device_address, which VMA is set up for
                return features.get(VkPhysicalDeviceBufferDeviceAddressFeatures.class, false,
                        VkPhysicalDeviceBufferDeviceAddressFeatures::bufferDeviceAddress);
            }
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceBufferDeviceAddressFeatures.class,
                        f -> f.bufferDeviceAddress(true));
            }
        };
    }

    /**
     * Partially bound descriptor bindings.
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature partialDescriptorBinding(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                return features.get(VkPhysicalDeviceDescriptorIndexingFeatures.class, false,
                        VkPhysicalDeviceDescriptorIndexingFeatures::descriptorBindingPartiallyBound);
            }
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceDescriptorIndexingFeatures.class,
                        f -> f.descriptorBindingPartiallyBound(true));
            }
        };
    }

    /**
     * Runtime-sized descriptor arrays.
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature runtimeDescriptorArray(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                return features.get(VkPhysicalDeviceDescriptorIndexingFeatures.class, false,
                        VkPhysicalDeviceDescriptorIndexingFeatures::runtimeDescriptorArray);
            }
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceDescriptorIndexingFeatures.class,
                        f -> f.runtimeDescriptorArray(true));
            }
        };
    }

    /**
     * Timeline semaphores.
     *
     * @param pass weight of supporting devices, or null if required
     * @return feature
     */
    static DeviceFeature timelineSemaphore(Float pass) {
        return new BooleanDeviceFeature(pass) {
            @Override
            protected boolean isFeatureSupported(PNextChain features) {
                return features.get(VkPhysicalDeviceTimelineSemaphoreFeatures.class, false,
                        VkPhysicalDeviceTimelineSemaphoreFeatures::timelineSemaphore);
            }
            @Override
            public void enableFeature(PNextChain features) {
                features.get(VkPhysicalDeviceTimelineSemaphoreFeatures.class,
                        f -> f.timelineSemaphore(true));
            }
        };
    }

    /**
     * Feature that is either supported or not.
     */
    abstract class BooleanDeviceFeature implements DeviceFeature {

        private final Float score;

        /**
         * Creates a feature.
         *
         * @param score weight of supporting devices, or null if required
         */
        public BooleanDeviceFeature(Float score) {
            this.score = score;
        }

        @Override
        public Float evaluateSupport(PNextChain features) {
            // a null score marks the feature as required: devices without it are rejected (null)
            // (explicit branches, since a conditional expression mixing float and Float unboxes the null)
            if (isFeatureSupported(features)) {
                return score != null ? score : 0f;
            }
            return score != null ? Float.valueOf(0f) : null;
        }

        @Override
        public boolean isSupported(PNextChain features) {
            return isFeatureSupported(features);
        }

        /**
         * Tests whether a device supports the feature.
         *
         * @param features features the device supports
         * @return true if supported
         */
        protected abstract boolean isFeatureSupported(PNextChain features);

    }

}
