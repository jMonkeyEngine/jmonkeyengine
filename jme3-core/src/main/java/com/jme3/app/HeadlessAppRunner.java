package com.jme3.app;

import com.jme3.app.AbstractAppRunner;
import com.jme3.app.App;
import com.jme3.app.AppRunner;
import com.jme3.app.WindowedAppRunner;

import java.util.concurrent.locks.LockSupport;

/**
 * Runs an update loop with no window or other resources of its own: each
 * frame it initializes and updates its {@link App}s, then waits until the
 * next frame is due. On shutdown it destroys the clients, in reverse order.
 *
 * <p>The loop always runs on a new thread, so a headless runner can be
 * started from another runner's loop, for example to run apps on a
 * background thread for as long as an app of the other runner exists.</p>
 *
 * <p>The runner never receives close requests, so
 * {@link App#requestClose(AppRunner)} is not called; the loop ends when it
 * is {@link #stop(boolean) stopped} or has no apps left.
 * {@link #restart()} only restarts the frame pacing.</p>
 *
 * <p>Unlike {@link WindowedAppRunner}, the frame rate is limited per runner
 * rather than through {@link com.jme3.system.Sync}, whose state is shared by
 * every thread, so headless runners do not disturb each other's or a
 * windowed runner's frame rate.</p>
 */
public class HeadlessAppRunner extends AbstractAppRunner {

    /** Frame rate used if none is given. */
    public static final int DEFAULT_FRAME_RATE = 60;

    private static final long NANOS_IN_SECOND = 1_000_000_000L;

    private volatile int frameRate;
    /** When the next frame is due, in {@link System#nanoTime()} time; only used on the loop thread. */
    private long nextFrame;

    /**
     * Creates a runner limited to {@link #DEFAULT_FRAME_RATE}.
     *
     * @param clients the clients to run, in the order they are initialized and updated
     */
    public HeadlessAppRunner(App... clients) {
        this(DEFAULT_FRAME_RATE, clients);
    }

    /**
     * @param frameRate the maximum number of frames per second, or zero or
     *                  less for no limit
     * @param clients the clients to run, in the order they are initialized and updated
     */
    public HeadlessAppRunner(int frameRate, App... clients) {
        super(clients);
        this.frameRate = frameRate;
    }

    @Override
    protected void onLoopStart() {
        nextFrame = System.nanoTime();
    }

    @Override
    protected void runFrame() {
        updateClients();
        limitFrameRate();
    }

    @Override
    protected void onRestart() {
        nextFrame = System.nanoTime();
    }

    @Override
    protected void onLoopEnd() {}

    /**
     * Waits until the next frame is due. Frames that are already late are
     * dropped rather than run back to back to catch up.
     */
    private void limitFrameRate() {
        int fps = frameRate;
        long now = System.nanoTime();
        if (fps <= 0) {
            nextFrame = now;
            return;
        }
        while (now - nextFrame < 0 && !Thread.currentThread().isInterrupted()) {
            LockSupport.parkNanos(nextFrame - now);
            now = System.nanoTime();
        }
        nextFrame = Math.max(nextFrame + NANOS_IN_SECOND / fps, now);
    }

    /**
     * Sets the maximum frame rate. Can be called from any thread; takes
     * effect from the next frame.
     *
     * @param frameRate the maximum number of frames per second, or zero or
     *                  less for no limit
     */
    public void setFrameRate(int frameRate) {
        this.frameRate = frameRate;
    }

    /**
     * Returns the maximum frame rate.
     *
     * @return the maximum number of frames per second, or zero or less for no limit
     */
    public int getFrameRate() {
        return frameRate;
    }

}
