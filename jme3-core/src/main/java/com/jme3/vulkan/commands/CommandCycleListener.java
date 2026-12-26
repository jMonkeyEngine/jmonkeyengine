package com.jme3.vulkan.commands;

import com.jme3.util.destruction.Destructable;

public interface CommandCycleListener {

    void onCmdSubmit();

    void onCmdComplete();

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
