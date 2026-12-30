package com.jme3.backend;

import com.jme3.buffer.RapidBuffer;

/**
 * Tracks which of a fixed number of frame-in-flight slots is currently active, so that
 * per-frame resources (such as {@link RapidBuffer}) know which of their backing copies to use
 * without each having to track frames themselves. Slots are cycled through in order, wrapping
 * back to 0 after the last.
 * <p>
 * This only tracks an index; it is not itself responsible for ensuring the device has
 * finished with a slot before the CPU reuses it. Call {@link #advance()} exactly once per
 * frame, after confirming (e.g. via a fence wait) that the device has finished with the
 * slot about to be reused.
 */
public class FrameCycle {

    private final int count;
    private int current = 0;
    private long frame = 0;
    private long completed = -1;

    /**
     * Creates a cycle.
     *
     * @param count number of frames in flight
     * @throws IllegalArgumentException if not positive
     */
    public FrameCycle(int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("Frame count must be positive.");
        }
        this.count = count;
    }

    /**
     * Advances to the next frame-in-flight slot, wrapping back to 0 after the last. Since the
     * caller has waited on the upcoming slot's fence, the frame that last used that slot is
     * recorded as completed.
     */
    public void advance() {
        current = (current + 1) % count;
        complete(++frame - count);
    }

    /**
     * Records that every frame up to and including {@code frame} has completed on the device,
     * e.g. after polling the fences of frames in flight or reading a timeline semaphore. This
     * lets resources be reused sooner than {@link #advance()} alone would allow. Values older
     * than the current completed frame are ignored.
     *
     * @param frame newest frame known to be completed
     */
    public void complete(long frame) {
        if (frame > this.frame) {
            throw new IllegalArgumentException("Frame " + frame + " has not started yet.");
        }
        completed = Math.max(completed, frame);
    }

    /**
     * Gets the currently active frame-in-flight slot, in {@code [0, count())}.
     *
     * @return current slot index
     */
    public int current() {
        return current;
    }

    /**
     * Gets the fixed number of frame-in-flight slots being cycled through.
     *
     * @return slot count
     */
    public int count() {
        return count;
    }

    /**
     * Returns the number of the current frame.
     *
     * @return frame number
     */
    public long frame() {
        return frame;
    }

    /**
     * Gets the newest frame whose device work is known to be finished. Every frame up to and
     * including the returned one has completed, so resources last used by those frames may be
     * modified or reused by the CPU. May lag behind the device, but never runs ahead of it.
     *
     * @return newest completed frame, or a value less than any {@link #frame() frame} if none has completed
     */
    public long completed() {
        return completed;
    }

}
