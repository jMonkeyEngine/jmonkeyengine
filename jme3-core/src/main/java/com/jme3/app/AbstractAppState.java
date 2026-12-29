package com.jme3.app;

import java.util.concurrent.atomic.AtomicBoolean;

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

    public boolean enable() {
        if (!enabled.getAndSet(true)) {
            if (initialized) {
                stateEnabled();
            }
            return true;
        }
        return false;
    }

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

    public boolean isEnabled() {
        return enabled.get();
    }

    protected abstract void stateInit(AppRunner runner);

    protected abstract void stateUpdate(AppRunner runner);

    protected abstract void stateDestroy(AppRunner runner);

    protected abstract void stateEnabled();

    protected abstract void stateDisabled();

}
