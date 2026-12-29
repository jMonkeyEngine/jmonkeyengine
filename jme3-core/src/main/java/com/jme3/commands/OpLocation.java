package com.jme3.commands;

public enum OpLocation {

    Host(true, false),
    Device(false, true),
    PreferHost(true, false),
    PreferDevice(false, true),
    DontCare(false, false),
    NoOp(false, false),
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
