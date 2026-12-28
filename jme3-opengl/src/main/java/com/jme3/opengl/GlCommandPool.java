package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.util.Flag;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * Command pool of an OpenGL engine. OpenGL has one queue, emulated as the single queue family
 * {@link GlEngine#QUEUE_FAMILY}, so pools for any queue allocate the same kind of command buffer.
 */
public class GlCommandPool implements CommandPool {

    private final GlEngine engine;
    private final Flag<Create> flags;
    private final long id = GlEngine.nextSyntheticHandle();
    private final List<WeakReference<GlCommandBuffer>> allocated = new ArrayList<>();
    private final ResourceLifecycle lifecycle;

    GlCommandPool(GlEngine engine, Flag<Create> flags) {
        this.engine = engine;
        this.flags = flags;
        lifecycle = new ResourceLifecycle(this, () -> {});
        engine.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public long getHandle() {
        return id;
    }

    @Override
    public CommandBuffer[] allocate(CommandBuffer.Level level, int n) {
        CommandBuffer[] buffers = new CommandBuffer[n];
        synchronized (allocated) {
            allocated.removeIf(r -> r.get() == null);
            for (int i = 0; i < n; i++) {
                GlCommandBuffer b = engine.createCommandBuffer(this);
                allocated.add(new WeakReference<>(b));
                buffers[i] = b;
            }
        }
        return buffers;
    }

    @Override
    public void reset(boolean releaseResources) {
        synchronized (allocated) {
            for (WeakReference<GlCommandBuffer> r : allocated) {
                GlCommandBuffer b = r.get();
                if (b != null) {
                    b.resetFromPool();
                }
            }
        }
    }

    @Override
    public Flag<Create> getFlags() {
        return flags;
    }

    /**
     * Returns the engine the pool belongs to.
     *
     * @return engine
     */
    public GlEngine getEngine() {
        return engine;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
