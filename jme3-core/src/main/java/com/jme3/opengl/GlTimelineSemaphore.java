package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.sync.TimelineSemaphore;

/**
 * Timeline semaphore of an OpenGL engine, a counter on the host. Command buffers execute their
 * OpenGL commands when submitted, and OpenGL orders later commands after them, so a submission
 * signals its semaphores as soon as its commands are issued: any later use of the resources it
 * wrote is ordered after it by the driver.
 */
public class GlTimelineSemaphore implements TimelineSemaphore {

    private final long id = GlEngine.nextSyntheticHandle();
    private final ResourceLifecycle lifecycle;
    private volatile long target;
    private long payload;

    GlTimelineSemaphore(GlEngine engine, long initialPayload) {
        this.target = initialPayload;
        this.payload = initialPayload;
        lifecycle = new ResourceLifecycle(this, () -> {});
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Raises the payload to {@code value}, waking threads waiting for it.
     *
     * @param value payload reached
     */
    public synchronized void signal(long value) {
        if (value > payload) {
            payload = value;
            notifyAll();
        }
    }

    /**
     * Waits until the payload reaches {@code value}.
     *
     * @return true if it was reached in time
     */
    synchronized boolean await(long value, long millis) {
        long deadline = System.currentTimeMillis() + millis;
        while (payload < value) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0 || millis <= 0) {
                return payload >= value;
            }
            try {
                wait(left);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return payload >= value;
            }
        }
        return true;
    }

    @Override
    public TimelineSemaphore setTargetPayload(long payload) {
        target = payload;
        return this;
    }

    @Override
    public TimelineSemaphore incrementTargetPayload() {
        target++;
        return this;
    }

    @Override
    public synchronized long getNativePayload() {
        return payload;
    }

    @Override
    public SignalEvent createEvent() {
        return new Event(target);
    }

    @Override
    public long getSemaphoreObject() {
        return id;
    }

    @Override
    public long getTargetPayload() {
        return target;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    private final class Event implements SignalEvent {

        private final long value;

        Event(long value) {
            this.value = value;
        }

        @Override
        public TimelineSemaphore getSemaphore() {
            return GlTimelineSemaphore.this;
        }

        @Override
        public boolean signaled() {
            return getNativePayload() >= value;
        }

        @Override
        public boolean awaitSignal(long waitMillis) {
            return await(value, waitMillis);
        }

        @Override
        public long getSemaphoreObject() {
            return id;
        }

        @Override
        public long getTargetPayload() {
            return value;
        }

    }

}
