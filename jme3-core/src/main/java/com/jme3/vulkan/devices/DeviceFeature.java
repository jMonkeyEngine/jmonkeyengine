package com.jme3.vulkan.devices;

import com.jme3.vulkan.util.PNextChain;
import org.lwjgl.vulkan.*;

public interface DeviceFeature {

    void enableFeature(PNextChain features);

    Float evaluateSupport(PNextChain features);

    /**
     * @param features features a device supports
     * @return true if the device supports this feature, so it can be enabled
     */
    boolean isSupported(PNextChain features);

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

    abstract class BooleanDeviceFeature implements DeviceFeature {

        private final Float score;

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

        protected abstract boolean isFeatureSupported(PNextChain features);

    }

}
