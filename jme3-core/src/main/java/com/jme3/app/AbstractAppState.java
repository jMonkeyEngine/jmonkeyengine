package com.jme3.app;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@link App} that can be enabled and disabled, with hooks for each stage of its life.
 *
 * <p>Subclasses implement the {@code state*} hooks: {@link #stateUpdate(AppRunner)} runs only while
 * enabled, and {@link #stateEnabled()} and {@link #stateDisabled()} run when the state changes
 * while initialized, as well as on initialization and destruction if enabled.
 */
public abstract class AbstractAppState implements App {

    private boolean initialized = false;
    private final AtomicBoolean enabled = new AtomicBoolean(true);

    @Override
    public void initialize(AppRunner runner) {
        stateInit(runner);
        initialized = true;
        if (enabled.get()) {
            stateEnabled();
        }
    }

    @Override
    public void update(AppRunner runner) {
        if (enabled.get()) {
            stateUpdate(runner);
        }
    }

    @Override
    public void requestClose(AppRunner runner) {}

    @Override
    public void destroy(AppRunner runner) {
        if (enabled.get()) {
            stateDisabled();
        }
        stateDestroy(runner);
        initialized = false;
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {}

    /**
     * Enables the state.
     *
     * @return true if it was disabled
     */
    public boolean enable() {
        if (!enabled.getAndSet(true)) {
            if (initialized) {
                stateEnabled();
            }
            return true;
        }
        return false;
    }

    /**
     * Disables the state.
     *
     * @return true if it was enabled
     */
    public boolean disable() {
        if (enabled.getAndSet(false)) {
            if (initialized) {
                stateDisabled();
            }
            return true;
        }
        return false;
    }

    /**
     * Tests whether this is initialized.
     *
     * @return true if initialized
     */
    public boolean isInitialized() {
        return initialized;
    }

    /**
     * Tests whether the state is enabled.
     *
     * @return true if enabled
     */
    public boolean isEnabled() {
        return enabled.get();
    }

    /**
     * Called on initialization.
     *
     * @param runner runner of the app
     */
    protected abstract void stateInit(AppRunner runner);

    /**
     * Called each frame while enabled.
     *
     * @param runner runner of the app
     */
    protected abstract void stateUpdate(AppRunner runner);

    /**
     * Called on destruction.
     *
     * @param runner runner of the app
     */
    protected abstract void stateDestroy(AppRunner runner);

    /**
     * Called when the state becomes enabled while initialized.
     */
    protected abstract void stateEnabled();

    /**
     * Called when the state becomes disabled while initialized.
     */
    protected abstract void stateDisabled();

}
