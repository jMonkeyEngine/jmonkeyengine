package com.jme3.vulkan.commands;

import java.util.function.Consumer;

public interface CommandAllocator {

    CommandBuffer[] allocate(CommandBuffer.Level level, int count);

    default CommandBuffer allocate(CommandBuffer.Level level) {
        return allocate(level, 1)[0];
    }

    default CommandBuffer submit(CommandBuffer.Level level, Consumer<CommandBuffer> commands) {
        CommandBuffer cmd = allocate(level);
        cmd.beginRecording();
        commands.accept(cmd);
        cmd.endRecording();
        cmd.submit();
        return cmd;
    }

}
