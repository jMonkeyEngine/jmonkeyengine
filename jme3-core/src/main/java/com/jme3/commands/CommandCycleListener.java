package com.jme3.commands;

import com.jme3.util.destruction.Destructable;

/**
 * Notified when a command buffer is submitted and completes.
 */
public interface CommandCycleListener {

    /**
     * Called when the command buffer is submitted.
     */
    void onCmdSubmit();

    /**
     * Called when the command buffer completes on the device.
     */
    void onCmdComplete();

    /**
     * Creates a listener destroying a resource on completion.
     *
     * @param resource resource to destroy
     * @return listener
     */
    static CommandCycleListener destroyOnComplete(Destructable resource) {
        return new CommandCycleListener() {
            @Override
            public void onCmdSubmit() {}
            @Override
            public void onCmdComplete() {
                resource.destroy();
            }
        };
    }

}
