package com.jme3.sync;

import com.jme3.util.destruction.Destructable;

/**
 * Lets the host wait for submitted work to complete on the device. A fence is signaled by the
 * submission it is passed to, and stays signaled until it is {@link #reset() reset}. Created by a
 * graphics backend through {@link com.jme3.backend.Engine#createFence(boolean)}.
 */
public interface Fence extends Destructable {

    /**
     * Blocks until this fence is signaled.
     *
     * @param timeoutMillis maximum time to wait, in milliseconds
     * @throws RuntimeException if the fence is not signaled within the time
     */
    void block(long timeoutMillis);

    /**
     * Blocks until this fence is signaled, then {@link #reset() resets} it.
     *
     * @param timeoutMillis maximum time to wait, in milliseconds
     * @throws RuntimeException if the fence is not signaled within the time
     */
    default void blockThenReset(long timeoutMillis) {
        block(timeoutMillis);
        reset();
    }

    /**
     * Returns this fence to the unsignaled state.
     */
    void reset();

    /**
     * Tests whether the fence is unsignaled.
     *
     * @return true if this fence is not signaled, so {@link #block(long)} would wait
     */
    boolean isBlocking();

    /**
     * Returns the native handle.
     *
     * @return native fence handle
     */
    long getId();

}
