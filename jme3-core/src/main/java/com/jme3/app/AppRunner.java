package com.jme3.app;

import java.util.concurrent.Executor;

/**
 * Runs a loop that drives any number of {@link App}s: initializes the
 * clients, updates them once per frame, and destroys them when the loop
 * stops. Implementations may set up and tear down their own resources
 * around the clients.
 *
 * <p>The loop stops on its own once it has no apps, so an app can end the
 * loop by removing itself. Apps should be added before the loop is
 * {@link #start(boolean) started}; a loop started without apps stops
 * before its first frame.</p>
 *
 * <p>Implementations decide which thread the loop runs on. The clients are
 * only used from that thread; the methods of this interface may be called
 * from any thread unless stated otherwise.</p>
 *
 * <p>Runners can be nested to run apps on other threads: a runner whose loop
 * runs on its own thread can be started when an app of another runner is
 * initialized, and stopped when that app is destroyed. Runners on different
 * threads should not share mutable state; instead, one runner passes work to
 * another with {@link #execute(Runnable)}, which runs it on that runner's
 * loop thread.</p>
 */
public interface AppRunner extends Executor {

    /**
     * Adds a client to the loop. The client is initialized on the loop thread
     * before its first update, and updated after the clients added before it.
     *
     * @param client the client to add
     */
    void addApp(App client);

    /**
     * Removes a client from the loop. If the client was initialized, it is
     * destroyed on the loop thread. Has no effect if the client was not added.
     * If no apps are left, including apps whose addition is still pending,
     * the loop stops before its next frame.
     *
     * @param client the client to remove
     */
    void removeApp(App client);

    /**
     * Removes the app of a type.
     *
     * @param type class of the app
     * @param <T> type of the app
     * @return removed app, or null
     */
    default <T extends App> T removeApp(Class<T> type) {
        T app = getApp(type);
        removeApp(app);
        return app;
    }

    /**
     * Returns the first client that is an instance of the given type, in the
     * order the clients were added. Clients that were added but not yet
     * initialized are included; clients that were removed are not.
     *
     * <p>Can be called from any thread, but the returned client must only be
     * used from this runner's loop thread. Other threads should pass work
     * involving it to {@link #execute(Runnable)}.</p>
     *
     * @param type the type of client to find
     * @param <T> the type of client
     * @return the client, or null if none matches
     */
    <T extends App> T getApp(Class<T> type);

    /**
     * Runs the task on the loop thread, before the next frame's clients are
     * updated. Tasks run in the order they are passed, after client additions
     * and removals requested before them. A task passed from the loop thread
     * runs on the next frame, not immediately.
     *
     * <p>Tasks passed while the loop is not running are kept until it starts.
     * Tasks still pending when the loop stops are discarded. If a task
     * throws, the loop shuts down as if a client had thrown.</p>
     *
     * <p>A thread must not block waiting for a task it passed to a runner
     * whose loop thread may in turn be waiting on that thread, for example
     * a runner that is stopping a nested runner with {@code stop(true)}.</p>
     *
     * @param task the task to run
     */
    @Override
    void execute(Runnable task);

    /**
     * Starts the loop. Does nothing if the loop is already running. If no
     * apps have been added, the loop stops before its first frame.
     *
     * <p>Implementations whose loop runs on the calling thread block until
     * the loop ends, and so cannot be started from another runner's
     * loop.</p>
     *
     * @param waitFor true to block until the loop has started
     */
    void start(boolean waitFor);

    /**
     * Requests the loop to stop. The clients and the runner's own resources
     * are destroyed on the loop thread before the loop ends.
     *
     * @param waitFor true to block until the loop has stopped; ignored when
     *                called from the loop thread
     */
    void stop(boolean waitFor);

    /**
     * Requests the runner to recreate its own resources, for example to apply
     * changed settings, at the start of the next frame. The clients are not
     * destroyed or initialized again. What is recreated depends on the
     * implementation; runners without such resources may do nothing.
     */
    void restart();

    /**
     * Returns true once the loop has started, until it stops.
     *
     * @return true if created
     */
    boolean isCreated();

    /**
     * Returns the timer of the loop. The loop updates it once per frame,
     * before the apps are updated, so {@link SystemTimer#getTimePerFrame()}
     * is the duration of the previous frame during {@link App#update(AppRunner)}.
     * Time spent starting, restarting or initializing apps is not counted.
     * Each runner has its own timer, so nested runners report their own
     * frame durations.
     *
     * @return the timer, or null while the loop is not running
     */
    SystemTimer getTimer();

    /**
     * Returns the time per frame.
     *
     * @return time in seconds
     */
    default float tpf() {
        return getTimer().getTimePerFrame();
    }

}
