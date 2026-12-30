package com.jme3.vulkan.devices;

import java.util.Objects;
import java.util.Set;

/**
 * Device extension a {@link LogicalDevice} can request, which weighs physical devices by whether
 * they support it. Devices supporting it gain the success weight, and others gain the fail weight
 * or are rejected if it is null. Equal by name.
 */
public class DeviceExtension {

    private final String name;
    private final Float success, fail;

    /**
     * Creates a critical extension with a success weight of 1.
     *
     * @param name extension name
     */
    public DeviceExtension(String name) {
        this(name, 1f, null);
    }

    /**
     * Creates a critical extension.
     *
     * @param name extension name
     * @param success weight of supporting devices
     */
    public DeviceExtension(String name, Float success) {
        this(name, success, null);
    }

    /**
     * Creates an extension.
     *
     * @param name extension name
     * @param success weight of supporting devices
     * @param fail weight of other devices, or null to reject them
     */
    public DeviceExtension(String name, Float success, Float fail) {
        this.name = name;
        this.success = success;
        this.fail = fail;
    }

    /**
     * Weighs a device by its extensions.
     *
     * @param extensions extensions the device supports
     * @return weight to add, or null to reject the device
     */
    public Float evaluate(Set<String> extensions) {
        return extensions.contains(name) ? success : fail;
    }

    /**
     * Returns the extension name.
     *
     * @return extension name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the weight of supporting devices.
     *
     * @return success weight
     */
    public Float getSuccessWeight() {
        return success;
    }

    /**
     * Returns the weight of other devices.
     *
     * @return fail weight, or null if they are rejected
     */
    public Float getFailWeight() {
        return fail;
    }

    /**
     * Tests whether devices without the extension are rejected.
     *
     * @return true if critical
     */
    public boolean isRejectOnFailure() {
        return fail == null;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        DeviceExtension that = (DeviceExtension) o;
        return Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }

    /**
     * Creates an extension that devices must support.
     *
     * @param name extension name
     * @return extension
     */
    public static DeviceExtension critical(String name) {
        return new DeviceExtension(name, 1f, null);
    }

    /**
     * Creates an extension that is enabled if supported.
     *
     * @param name extension name
     * @param successWeight weight of supporting devices
     * @return extension
     */
    public static DeviceExtension optional(String name, float successWeight) {
        return new DeviceExtension(name, successWeight, 0f);
    }

}
