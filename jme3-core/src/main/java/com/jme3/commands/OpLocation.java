package com.jme3.commands;

/**
 * Where an operation runs, or ran.
 */
public enum OpLocation {

    /**
     * Must run on the host.
     */
    Host(true, false),
    /**
     * Must run on the device.
     */
    Device(false, true),
    /**
     * Prefers the host.
     */
    PreferHost(true, false),
    /**
     * Prefers the device.
     */
    PreferDevice(false, true),
    /**
     * Either.
     */
    DontCare(false, false),
    /**
     * Nothing to do.
     */
    NoOp(false, false),
    /**
     * The operation failed.
     */
    Failed(false, false);

    private final boolean host, device;

    OpLocation(boolean host, boolean device) {
        this.host = host;
        this.device = device;
    }

    /**
     * Tests whether this is host biased.
     *
     * @return true if host biased
     */
    public boolean isHostBiased() {
        return host;
    }

    /**
     * Tests whether this is device biased.
     *
     * @return true if device biased
     */
    public boolean isDeviceBiased() {
        return device;
    }

}
