package com.jme3.vulkan.commands;

import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.sync.TimelineSemaphore;
import com.jme3.vulkan.sync.VulkanTimelineSemaphore;

import java.util.Deque;
import java.util.LinkedList;
import java.util.concurrent.TimeUnit;

@Deprecated // deprecated but keep for future reference
public class ImmediateCommands {

    private final VulkanCommandPool pool;
    private final int maxAlloc;
    private final Deque<CachedCmdBuffer> buffers = new LinkedList<>();
    private final TimelineSemaphore completion;
    private int numAllocs = 0;

    public ImmediateCommands(VulkanCommandPool pool) {
        this(pool, 64);
    }

    /**
     *
     * @param pool allocating command pool
     * @param maxAlloc maximum number of buffers that may be allocated (unbounded if not positive)
     */
    public ImmediateCommands(VulkanCommandPool pool, int maxAlloc) {
        assert pool.getFlags().contains(CommandPool.Create.ResetCommandBuffer) : "Command pool must allow buffers to be reset.";
        this.pool = pool;
        this.maxAlloc = maxAlloc;
        this.completion = new VulkanTimelineSemaphore(pool.getDevice());
    }

    /**
     * Acquires an available {@link CommandBuffer}. If no existing buffer is available,
     * either a new buffer is created or this method blocks until one becomes available.
     * This method automatically {@link CommandBuffer#reset() resets} the returned command
     * buffer.
     *
     * @return command buffer
     */
    public CommandBuffer acquire() {
        CachedCmdBuffer cmd = buffers.peek();
        if (cmd == null || (!cmd.event.signaled() && (maxAlloc <= 0 || numAllocs < maxAlloc))) {
            cmd = new CachedCmdBuffer(pool.allocate(CommandBuffer.Level.Primary));
            numAllocs++;
        } else {
            //noinspection DataFlowIssue
            (cmd = buffers.poll()).event.awaitSignal(TimeUnit.SECONDS.toMillis(5));
        }
        cmd.cmd.reset();
        // listeners are cleared on completion, so register for every cycle
        cmd.cmd.addListener(cmd);
        return cmd.cmd;
    }

    public int getNumAllocatedBuffers() {
        return numAllocs;
    }

    public int getMaxAllocatedBuffers() {
        return maxAlloc;
    }

    private class CachedCmdBuffer implements CommandCycleListener {

        private final CommandBuffer cmd;
        private TimelineSemaphore.SignalEvent event;

        public CachedCmdBuffer(CommandBuffer cmd) {
            this.cmd = cmd;
        }

        @Override
        public void onCmdSubmit() {
            if (!buffers.isEmpty()) {
                cmd.await(buffers.peekLast().cmd.getCompletionSignal(), PipelineStage.AllCommands);
            }
            buffers.add(this);
            event = cmd.signalEvent(completion);
        }

        @Override
        public void onCmdComplete() {}

    }

}
