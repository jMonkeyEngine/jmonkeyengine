package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.sync.Fence;

import java.util.concurrent.TimeUnit;

import static org.lwjgl.opengl.GL32.*;

/**
 * Fence of an OpenGL engine. A submission given the fence inserts an OpenGL sync object
 * ({@code glFenceSync}) after its commands, which {@link #block(long)} waits for; contexts without
 * sync objects finish all commands ({@code glFinish}) instead. Waiting must happen on the engine's
 * thread while a sync object is pending.
 */
public class GlFence implements Fence {

    private final GlEngine engine;
    private final long id = GlEngine.nextSyntheticHandle();
    private final ResourceLifecycle lifecycle;
    private final long[] sync = new long[1];
    private volatile boolean signaled;

    GlFence(GlEngine engine, boolean signaled) {
        this.engine = engine;
        this.signaled = signaled;
        long[] s = sync;
        lifecycle = new ResourceLifecycle(this, () -> engine.runOnGlThread(() -> {
            if (s[0] != 0L) {
                glDeleteSync(s[0]);
                s[0] = 0L;
            }
        }));
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Called on the engine's thread when a submission given this fence has issued its commands.
     */
    void submitted() {
        if (engine.getCaps().fenceSync) {
            if (sync[0] != 0L) {
                glDeleteSync(sync[0]);
            }
            sync[0] = glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            signaled = false;
        } else {
            glFinish();
            signaled = true;
        }
    }

    /**
     * Signals the fence at once, for operations that complete on the host.
     */
    void signalNow() {
        signaled = true;
    }

    @Override
    public void block(long timeoutMillis) {
        if (signaled) {
            return;
        }
        if (sync[0] == 0L) {
            // nothing pending could ever signal it
            return;
        }
        engine.checkGlThread();
        long ns = TimeUnit.MILLISECONDS.toNanos(Math.max(0L, Math.min(timeoutMillis, Long.MAX_VALUE / 1_000_000L)));
        int result = glClientWaitSync(sync[0], GL_SYNC_FLUSH_COMMANDS_BIT, ns);
        if (result == GL_ALREADY_SIGNALED || result == GL_CONDITION_SATISFIED) {
            release();
        } else if (result == GL_WAIT_FAILED) {
            throw new IllegalStateException("Failed to wait for OpenGL fence.");
        }
    }

    private void release() {
        glDeleteSync(sync[0]);
        sync[0] = 0L;
        signaled = true;
    }

    @Override
    public void reset() {
        signaled = false;
        long old = sync[0];
        sync[0] = 0L;
        if (old != 0L) {
            engine.runOnGlThread(() -> glDeleteSync(old));
        }
    }

    @Override
    public boolean isBlocking() {
        if (signaled) {
            return false;
        }
        if (sync[0] != 0L && engine.isGlThread()) {
            if (glGetSynci(sync[0], GL_SYNC_STATUS, null) == GL_SIGNALED) {
                release();
                return false;
            }
        }
        return true;
    }

    @Override
    public long getId() {
        return id;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
