package com.jme3.window;

import com.jme3.system.NanoTimer;
import com.jme3.system.SystemTimer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base class for {@link AppRunner}s. It manages the loop thread, the
 * clients and the loop's lifecycle; subclasses only provide what happens on
 * start, on each frame, on restart and on end.
 *
 * <p>{@link #run()} calls {@link #onLoopStart()}, then repeatedly applies a
 * pending restart ({@link #onRestart()}), applies pending client additions and
 * removals and runs pending {@link #execute(Runnable) tasks}, in the order
 * they were requested, and calls {@link #runFrame()}, until the loop is
 * stopped or no clients are left, including clients whose addition is still
 * pending. It then destroys the initialized clients, in reverse order, and
 * calls {@link #onLoopEnd()}. If anything throws, every client is passed the error
 * through {@link App#handleAppError(AppRunner, Thread, Throwable)} before the
 * loop shuts down.</p>
 *
 * <p>Subclasses initialize and update the clients from {@link #runFrame()} by
 * calling {@link #updateClients()}.</p>
 */
public abstract class AbstractAppRunner implements AppRunner, Runnable {

    private static final Logger LOGGER = Logger.getLogger(AbstractAppRunner.class.getName());

    /**
     * A client of the loop, with whether it has been initialized.
     */
    private static class ClientEntry {

        final App client;
        boolean initialized = false;

        ClientEntry(App client) {
            this.client = client;
        }

    }

    /**
     * A pending addition or removal of a client. Unlike tasks, changes still
     * pending when the loop stops are kept and applied when it starts again.
     */
    private interface ClientChange extends Runnable {}

    private class ClientAdd implements ClientChange {

        private final App toAdd;

        public ClientAdd(App toAdd) {
            this.toAdd = toAdd;
        }

        @Override
        public void run() {
            clients.add(new ClientEntry(toAdd));
        }

    }

    private class ClientRemove implements ClientChange {

        private final App toRemove;

        public ClientRemove(App toRemove) {
            this.toRemove = toRemove;
        }

        @Override
        public void run() {
            for (Iterator<ClientEntry> it = clients.iterator(); it.hasNext(); ) {
                ClientEntry e = it.next();
                if (e.client == toRemove) {
                    it.remove();
                    destroyClient(e);
                    return;
                }
            }
        }

    }

    /** Clients in the order they were added; only used on the loop thread. */
    private final List<ClientEntry> clients = new ArrayList<>();
    /** Clients in the order they were added, including pending additions, for lookups from any thread. */
    private final List<App> registered = new CopyOnWriteArrayList<>();
    /** Client changes and tasks waiting to run on the loop thread, in request order. */
    private final Queue<Runnable> pending = new ConcurrentLinkedQueue<>();
    /** Keeps {@link #registered} in the same order as the changes in {@link #pending}. */
    private final Object changeLock = new Object();
    private NanoTimer timer;
    private Thread loopThread;

    private final Object createdLock = new Object();
    private boolean created = false;
    private final AtomicBoolean needClose = new AtomicBoolean(false);
    private final AtomicBoolean needRestart = new AtomicBoolean(false);

    /**
     * @param clients the clients to run, in the order they are initialized and updated
     */
    protected AbstractAppRunner(App... clients) {
        for (App c : clients) {
            addApp(c);
        }
    }

    /**
     * Adds a client to the loop. Can be called from any thread; the change is
     * applied on the loop thread before the next frame.
     *
     * @param client the client to add
     */
    @Override
    public void addApp(App client) {
        synchronized (changeLock) {
            registered.add(client);
            pending.add(new ClientAdd(client));
        }
    }

    /**
     * Removes a client from the loop. Can be called from any thread; the
     * change is applied on the loop thread before the next frame.
     *
     * @param client the client to remove
     */
    @Override
    public void removeApp(App client) {
        synchronized (changeLock) {
            registered.remove(client);
            pending.add(new ClientRemove(client));
        }
    }

    @Override
    public <T extends App> T getApp(Class<T> type) {
        for (App c : registered) {
            if (type.isInstance(c)) {
                return type.cast(c);
            }
        }
        return null;
    }

    /**
     * Runs the task on the loop thread before the next frame. Can be called
     * from any thread.
     *
     * @param task the task to run
     */
    @Override
    public void execute(Runnable task) {
        if (task == null) {
            throw new NullPointerException("Task cannot be null.");
        }
        pending.add(task);
    }

    /**
     * Starts the loop. Does nothing if the loop is already running. The loop
     * runs on a new thread, unless {@link #runOnCallingThread()} returns true.
     *
     * @param waitFor true to block until the loop has started; ignored when
     *                the loop runs on the calling thread, in which case this
     *                method blocks until the loop ends
     */
    @Override
    public void start(boolean waitFor) {
        if (loopThread != null && loopThread.isAlive()) {
            LOGGER.warning("start() called when the update loop is already running!");
            return;
        }
        needClose.set(false);
        needRestart.set(false);
        if (runOnCallingThread()) {
            loopThread = Thread.currentThread();
            if (waitFor) {
                LOGGER.warning("start(true) is not supported when the loop runs on the calling thread!");
            }
            run();
        } else {
            loopThread = new Thread(this, "jME3 Main");
            loopThread.start();
            if (waitFor) {
                waitFor(true);
            }
        }
    }

    @Override
    public void stop(boolean waitFor) {
        needClose.set(true);
        if (waitFor && Thread.currentThread() != loopThread) {
            waitFor(false);
        }
    }

    @Override
    public void restart() {
        if (isCreated()) {
            needRestart.set(true);
        } else {
            LOGGER.warning("Update loop is not running, cannot restart.");
        }
    }

    /**
     * Runs the loop on the calling thread until it is stopped. Use
     * {@link #start(boolean)} instead, unless the caller manages the thread.
     */
    @Override
    public void run() {
        try {
            timer = new NanoTimer();
            onLoopStart();
            // startup time is not part of the first frame
            timer.reset();
            setCreated(true);
            while (!needClose.get()) {
                if (needRestart.getAndSet(false)) {
                    onRestart();
                    timer.reset();
                }
                runPending();
                // counts additions still pending, so a deferred addition keeps the loop alive
                if (registered.isEmpty()) {
                    LOGGER.fine("No apps left to run, stopping the update loop.");
                    needClose.set(true);
                    break;
                }
                runFrame();
            }
        } catch (Throwable t) {
            // so clients added before the error are told about it
            applyClientChanges();
            for (ClientEntry e : clients) {
                try {
                    e.client.handleAppError(this, Thread.currentThread(), t);
                } catch (Throwable t2) {
                    LOGGER.log(Level.SEVERE, "Update client failed to handle an error", t2);
                }
            }
        } finally {
            shutdown();
        }
    }

    /**
     * Returns true if the loop should run on the thread that calls
     * {@link #start(boolean)}, instead of on a new thread.
     *
     * @return true to run on the calling thread; false by default
     */
    protected boolean runOnCallingThread() {
        return false;
    }

    /**
     * Called on the loop thread when the loop starts, before the first frame.
     * If this throws, the loop shuts down.
     */
    protected abstract void onLoopStart();

    /**
     * Called on the loop thread once per iteration of the loop, after pending
     * client changes are applied. Implementations call {@link #updateClients()}
     * to initialize and update the clients.
     */
    protected abstract void runFrame();

    /**
     * Called on the loop thread before the next frame, after
     * {@link #restart()} is requested. Does nothing by default.
     */
    protected void onRestart() {}

    /**
     * Called on the loop thread when the loop ends, after the clients are
     * destroyed. Also called if {@link #onLoopStart()} failed, so it must
     * handle partially started state.
     */
    protected abstract void onLoopEnd();

    /**
     * Initializes the clients that are not initialized yet, updates the
     * {@link #getTimer() timer}, then updates all clients, in the order they
     * were added. Must be called from {@link #runFrame()}, once per frame.
     *
     * <p>If any client is initialized, the timer is reset first, so the time
     * spent initializing is not reported as the frame's duration.</p>
     */
    protected void updateClients() {
        boolean initialized = false;
        for (ClientEntry e : clients) {
            if (!e.initialized) {
                e.client.initialize(this);
                e.initialized = true;
                initialized = true;
            }
        }
        if (initialized) {
            timer.reset();
        }
        timer.update();
        for (ClientEntry e : clients) {
            e.client.update(this);
        }
    }

    /**
     * Passes a close request to every client, for example when the user asks
     * the application to exit. The clients decide whether to stop the loop.
     */
    protected void requestClientsClose() {
        for (ClientEntry e : clients) {
            e.client.requestClose(this);
        }
    }

    /**
     * Returns true if {@link #stop(boolean)} was called, so the loop ends
     * after the current frame.
     *
     * @return true if a stop is requested
     */
    protected boolean isStopRequested() {
        return needClose.get();
    }

    /**
     * Runs the client changes and tasks pending at the start of the call.
     * Those queued while running, for example by a task, wait for the next
     * frame.
     */
    private void runPending() {
        for (int n = pending.size(); n > 0; n--) {
            Runnable r = pending.poll();
            if (r == null) {
                break;
            }
            r.run();
        }
    }

    /**
     * Applies all pending client changes without running pending tasks.
     */
    private void applyClientChanges() {
        for (Iterator<Runnable> it = pending.iterator(); it.hasNext(); ) {
            Runnable r = it.next();
            if (r instanceof ClientChange) {
                it.remove();
                r.run();
            }
        }
    }

    /**
     * Destroys the client if it was initialized, so it can be initialized
     * again if the loop is started again.
     */
    private void destroyClient(ClientEntry e) {
        if (!e.initialized) {
            return;
        }
        e.initialized = false;
        try {
            e.client.destroy(this);
        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "Failed to destroy an update client", t);
        }
    }

    private void shutdown() {
        try {
            // in reverse order, so clients can rely on the ones added before them
            for (int i = clients.size() - 1; i >= 0; i--) {
                destroyClient(clients.get(i));
            }
        } finally {
            try {
                onLoopEnd();
            } catch (Throwable t) {
                LOGGER.log(Level.SEVERE, "Failed to end the update loop", t);
            }
            // client changes are kept for the next start, tasks are discarded
            pending.removeIf(r -> !(r instanceof ClientChange));
            timer = null;
            setCreated(false);
        }
    }

    private void setCreated(boolean created) {
        synchronized (createdLock) {
            this.created = created;
            createdLock.notifyAll();
        }
    }

    private void waitFor(boolean createdVal) {
        synchronized (createdLock) {
            while (created != createdVal) {
                // the loop may have ended without starting
                if (createdVal && !loopThread.isAlive()) {
                    return;
                }
                try {
                    createdLock.wait(100);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    @Override
    public boolean isCreated() {
        synchronized (createdLock) {
            return created;
        }
    }

    @Override
    public SystemTimer getTimer() {
        return timer;
    }

}
