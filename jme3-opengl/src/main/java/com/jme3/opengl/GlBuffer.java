package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.memory.MemoryProp;
import com.jme3.buffer.BufferType;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.memory.MemoryTracker;
import com.jme3.memory.RangeMemoryTracker;
import com.jme3.commands.CommandBuffer;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL15.*;

/**
 * {@link GpuBuffer} backed by an OpenGL buffer object.
 * <p>
 * Host visible buffers keep a host copy of their contents, which {@link #cache()} returns. Writes
 * to it, whether tracked by the {@link DataBuffer} or announced by {@link GpuBuffer#flushCache(CommandBuffer)}, are
 * uploaded with {@code glBufferSubData} when a command that reads the buffer executes, so the
 * driver orders them after the commands that already read the old contents. Writes by commands
 * are downloaded into the host copy by {@link GpuBuffer#invalidateCache(CommandBuffer)}.
 * <p>
 * Host visible buffers report no {@link MemoryProp#HostCoherent} memory, so code written for any
 * graphics API flushes after raw writes through {@link DataBuffer#getAddress()}.
 * <p>
 * Buffers can be created off the engine's thread, for example by asset loaders: the buffer
 * object is then created on the engine's thread before it is first used there.
 */
public class GlBuffer implements GpuBuffer {

    private final GlEngine engine;
    private final GlName name;
    private final BufferType type;
    private final int capacity;
    private final Flag<Role> roles;
    private final Flag<MemoryProp> memProps;
    private final ByteBuffer shadow;
    private final DataBuffer cache;
    private final RangeMemoryTracker dirty = new RangeMemoryTracker();
    private final ResourceLifecycle lifecycle;
    private boolean deviceNewer = false;
    private long version = 0;

    /**
     * @param engine engine creating the buffer
     * @param type how the buffer is used
     * @param capacity size in bytes
     * @param roles what the buffer is used for
     * @param shadow whether to keep a host copy even if the buffer is not host visible, for modes
     *               that need one to copy or read buffers on the host
     */
    GlBuffer(GlEngine engine, BufferType type, int capacity, Flag<Role> roles, boolean shadow) {
        this.engine = engine;
        this.capacity = capacity;
        this.roles = roles;
        this.type = type;
        boolean hostVisible = type != BufferType.Local;
        switch (type) {
            case Local: memProps = Flag.of(MemoryProp.DeviceLocal); break;
            case Dynamic: memProps = Flag.of(MemoryProp.DeviceLocal, MemoryProp.HostVisible); break;
            case Readback: memProps = Flag.of(MemoryProp.HostVisible, MemoryProp.HostCached); break;
            default: memProps = Flag.of(MemoryProp.HostVisible); break;
        }
        if (hostVisible || shadow) {
            this.shadow = MemoryUtil.memCalloc(Math.max(capacity, 1));
            this.shadow.limit(capacity);
            this.cache = hostVisible ? new DataBuffer(this.shadow, dirty) : null;
        } else {
            this.shadow = null;
            this.cache = null;
        }
        name = new GlName(engine, this::createObject);
        // the destroyer must not reference this, or the leak backstop could never see it
        GlName nm = name;
        ByteBuffer s = this.shadow;
        lifecycle = new ResourceLifecycle(this, () -> nm.delete(n -> {
            if (n != 0) {
                engine.unregisterBuffer(n);
                glDeleteBuffers(n);
            }
            // freed on the engine's thread, after queued commands that upload from it
            if (s != null) {
                MemoryUtil.memFree(s);
            }
        }));
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Creates the buffer object, on the engine's thread.
     *
     * @return its name
     */
    private int createObject() {
        int n = glGenBuffers();
        int target = engine.getScratchBufferTarget();
        glBindBuffer(target, n);
        glBufferData(target, capacity, usage(type));
        glBindBuffer(target, 0);
        engine.registerBuffer(n, this);
        return n;
    }

    private static int usage(BufferType type) {
        switch (type) {
            case Local: return GL_STATIC_DRAW;
            case Dynamic: return GL_DYNAMIC_DRAW;
            case Readback: return GL_STREAM_READ;
            default: return GL_STREAM_DRAW;
        }
    }

    /**
     * Uploads the writes to the host copy that were not uploaded yet. Called on the engine's
     * thread before commands read the buffer.
     */
    public void sync() {
        if (shadow == null || dirty.isEmpty()) {
            return;
        }
        int target = engine.getScratchBufferTarget();
        glBindBuffer(target, name.get());
        for (MemoryTracker.Island i : dirty) {
            int start = Math.max(0, i.getStart()), end = Math.min(capacity, i.getEnd());
            if (end > start) {
                nglBufferSubData(target, start, end - start, MemoryUtil.memAddress(shadow) + start);
            }
        }
        glBindBuffer(target, 0);
        dirty.clear();
        version++;
    }

    /**
     * Records that a command wrote to the buffer, so the host copy is stale until
     * {@link GpuBuffer#invalidateCache(CommandBuffer)}.
     */
    public void markDeviceWritten() {
        deviceNewer = true;
        version++;
    }

    /**
     * Marks part of the host copy as written, to be uploaded by {@link #sync()}. Used by modes
     * that copy buffers on the host.
     */
    void markHostWritten(int offset, int size) {
        dirty.add(offset, size);
    }

    /**
     * Returns the host copy of the contents.
     *
     * @return host copy of the contents, or null if the buffer keeps none
     */
    public ByteBuffer getShadow() {
        return shadow;
    }

    /**
     * Returns the version of the contents.
     *
     * @return number that changes whenever the contents may have changed
     */
    public long getVersion() {
        return version;
    }

    /**
     * Returns the OpenGL buffer name.
     *
     * @return buffer name
     */
    public int getName() {
        return name.get();
    }

    @Override
    public DataBuffer cache() {
        if (cache == null) {
            throw new IllegalStateException("Memory mapping unavailable.");
        }
        return cache;
    }

    @Override
    public void flushCache(CommandBuffer cmd) {
        if (cache != null) {
            dirty.add(0, capacity);
            version++;
        }
    }

    /**
     * Downloads the contents written by commands into the host copy. Must be called on the
     * engine's thread if commands wrote to the buffer since the last call.
     */
    @Override
    public void invalidateCache(CommandBuffer cmd) {
        if (cache != null) {
            refreshShadow();
        }
    }

    /**
     * Downloads the contents written by commands into the host copy, if there is one.
     */
    void refreshShadow() {
        if (shadow == null || !deviceNewer) {
            return;
        }
        engine.checkGlThread();
        // writes to the host copy not uploaded yet would otherwise be lost
        sync();
        int target = engine.getScratchBufferTarget();
        glBindBuffer(target, name.get());
        nglGetBufferSubData(target, 0, capacity, MemoryUtil.memAddress(shadow));
        glBindBuffer(target, 0);
        deviceNewer = false;
    }

    @Override
    public int capacity() {
        return capacity;
    }

    @Override
    public int offset() {
        return 0;
    }

    @Override
    public long getHandle() {
        return name.get();
    }

    @Override
    public Flag<Role> getRoles() {
        return roles;
    }

    @Override
    public Flag<MemoryProp> getMemoryProperties() {
        return memProps;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
