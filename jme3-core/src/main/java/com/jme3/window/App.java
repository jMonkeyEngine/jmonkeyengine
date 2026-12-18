package com.jme3.window;

/**
 * A client of an {@link AppRunner}, which initializes it, updates it once per
 * frame, and destroys it.
 *
 * <p>All methods are called on the runner's loop thread, and are passed the
 * runner calling them, so an app does not need to keep a reference to it.
 * The app's state should only be used from that thread; other threads pass
 * work to it with {@link AppRunner#execute(Runnable)}.</p>
 *
 * <p>The lifecycle of an app is:</p>
 * <ol>
 *     <li>{@link #initialize(AppRunner)}, before the app's first update after
 *     it is added or the loop starts;</li>
 *     <li>{@link #update(AppRunner)}, once per frame;</li>
 *     <li>{@link #destroy(AppRunner)}, when the app is removed or the loop
 *     stops.</li>
 * </ol>
 * <p>An app may go through this lifecycle more than once, if it is added
 * again or its runner is started again, so {@link #destroy(AppRunner)}
 * should leave it ready to be initialized again.
 * {@link #requestClose(AppRunner)} and
 * {@link #handleAppError(AppRunner, Thread, Throwable)} may be called at any
 * point in between.</p>
 */
public interface App {

    /**
     * Initializes the app. Called once before the app's first update. All
     * apps pending initialization on a frame are initialized before any app
     * is updated on that frame, so apps can look each other up with
     * {@link AppRunner#getApp(Class)} during their first update.
     *
     * <p>If this throws, the loop shuts down, and {@link #destroy(AppRunner)}
     * is not called for this app; any resources created before the failure
     * must be released here.</p>
     *
     * @param runner the runner the app was added to
     */
    void initialize(AppRunner runner);

    /**
     * Updates the app. Called once per frame, after the runner's
     * {@link AppRunner#getTimer() timer} is updated, and after the apps added
     * before this one are updated.
     *
     * <p>If this throws, the loop shuts down.</p>
     *
     * @param runner the runner the app was added to
     */
    void update(AppRunner runner);

    /**
     * Called when the runner is asked to close from outside the apps, for
     * example by the user. The runner does not stop on its own: the app
     * decides whether to stop it, for example with
     * {@code runner.stop(false)}, or to ignore the request. Every app is
     * passed the request, so the loop keeps running only if no app stops it.
     *
     * <p>May be called before the app is initialized. Runners with no source
     * of close requests never call this.</p>
     *
     * @param runner the runner the app was added to
     */
    void requestClose(AppRunner runner);

    /**
     * Destroys the app, releasing what it created in
     * {@link #initialize(AppRunner)} and since. Called only if the app was
     * initialized: when it is removed from the runner, or when the loop
     * stops. On stop, apps are destroyed in the reverse order they were
     * added, so an app can rely on the apps added before it until it is
     * destroyed. The runner's own resources are destroyed afterwards.
     *
     * <p>Exceptions thrown from this method are logged and do not prevent
     * other apps from being destroyed.</p>
     *
     * @param runner the runner the app was added to
     */
    void destroy(AppRunner runner);

    /**
     * Called when an error ends the loop, whether it was thrown by this app,
     * another app, a task or the runner itself. Every app is passed the
     * error, including apps not yet initialized, after which the loop shuts
     * down as usual and initialized apps are {@link #destroy(AppRunner)
     * destroyed}.
     *
     * <p>Exceptions thrown from this method are logged and do not prevent
     * other apps from handling the error.</p>
     *
     * @param runner the runner the app was added to
     * @param thread the thread the error was thrown on
     * @param error the error
     */
    void handleAppError(AppRunner runner, Thread thread, Throwable error);

}
