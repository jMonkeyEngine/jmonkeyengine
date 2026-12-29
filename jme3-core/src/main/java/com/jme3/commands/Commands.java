package com.jme3.commands;

import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/**
 * Provides each thread with the command buffer its commands are recorded into, so code deep in a
 * call stack (e.g. a {@link com.jme3.util.struct.StructList} growing its buffer) can record
 * commands without a command buffer being passed down to it.
 * <p>
 * A thread opens a session for a buffer it records and submits itself with {@link #start}.
 * Code needing a command buffer opens one with {@link #acquire()}, which records into the
 * thread's current session if one is open; otherwise it records into a temporary command buffer,
 * which is submitted and waited on when the session closes. Sessions are closed with
 * try-with-resources, in the reverse order they were opened, on the thread that opened them:
 * <pre>{@code
 * try (Commands.Session s = Commands.acquire()) {
 *     s.get().cmdCopy(src, dst, copy, OpLocation.PreferHost);
 * } // a temporary buffer has completed on the device here
 * }</pre>
 * <p>
 * Command buffers allocated from one pool must not be used by two threads at once, so each
 * thread allocates its temporary buffer from its own pool, created on the thread's first
 * temporary session by the {@link #setTemporaryPools factory}. Temporary sessions on different
 * threads therefore run concurrently. A thread has at most one temporary session open at a
 * time, since sessions opened inside it borrow its buffer, so each thread's pool holds a single
 * buffer, which is reset and reused by every temporary session of the thread.
 */
public final class Commands {

    private Commands() {}

    private static final ThreadLocal<Deque<Session>> sessions = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Context> contexts = new ThreadLocal<>();
    // every context created by the current factory, so their pools can be destroyed with it
    private static final List<Context> created = new ArrayList<>();
    private static Supplier<CommandPool> poolFactory;
    // incremented whenever the factory changes, invalidating every thread's context
    private static volatile int generation = 0;

    /**
     * Sets the factory of the pools temporary command buffers are allocated from, for
     * {@link #acquire()} on a thread with no open session. Each thread creates its own pool with
     * the factory, on the thread's first temporary session. The pools created by the previous
     * factory are destroyed, so every temporary session must be closed before the factory is
     * replaced; it should be replaced with null before the engine creating the pools is
     * destroyed.
     * <p>
     * Pools are owned by this class, and live until the factory is replaced, even if the thread
     * that created one ends.
     *
     * @param factory creates a new pool on each call, with
     *                {@link CommandPool.Create#ResetCommandBuffer} so its buffer can be reused,
     *                and whose queue supports the commands recorded in temporary sessions, e.g. a
     *                graphics queue; or null to allow no temporary sessions
     */
    public static synchronized void setTemporaryPools(Supplier<CommandPool> factory) {
        for (Context c : created) {
            c.pool.destroy();
        }
        created.clear();
        poolFactory = factory;
        generation++;
    }

    /**
     * Opens a session recording into {@code cmd} on the current thread. {@code cmd} is recorded
     * and submitted by the caller: it must be recording while the session is open, and the
     * session does not submit it.
     *
     * @param cmd command buffer the caller records and submits
     * @return new session, to be closed on this thread
     */
    public static Session start(CommandBuffer cmd) {
        return new Session(cmd, null);
    }

    /**
     * Opens a session recording into the current thread's command buffer: the buffer of the
     * thread's innermost open session, or if no session is open, the thread's temporary command
     * buffer, which is submitted when the session closes, and waited on until it completes.
     *
     * @return new session, to be closed on this thread
     * @throws IllegalStateException if a temporary buffer is needed but no
     *                               {@link #setTemporaryPools pool factory} is set
     */
    public static Session acquire() {
        Session current = sessions.get().peek();
        if (current != null) {
            return new Session(current.cmd, null);
        }
        return threadContext().open();
    }

    /**
     * Gets the command buffer of the current thread's innermost open session. Code that may run
     * outside a session should open one with {@link #acquire()} instead.
     *
     * @return command buffer being recorded
     * @throws IllegalStateException if the current thread has no open session
     */
    public static CommandBuffer get() {
        Session current = sessions.get().peek();
        if (current == null) {
            throw new IllegalStateException("No command session is open.");
        }
        return current.cmd;
    }

    /**
     * Tests whether the current thread has a session.
     *
     * @return true if the current thread has an open session
     */
    public static boolean isActive() {
        return !sessions.get().isEmpty();
    }

    /**
     * Gets the current thread's context, creating it with the current factory if the thread has
     * none yet or its context was created by a previous factory.
     */
    private static Context threadContext() {
        Context c = contexts.get();
        if (c != null && c.generation == generation) {
            return c;
        }
        // synchronized so the factory is never replaced between creating a pool and recording it
        // for destruction, and because creating a pool registers it with the device's lifecycle
        synchronized (Commands.class) {
            if (poolFactory == null) {
                throw new IllegalStateException("No command session is open and no temporary command pool factory is set.");
            }
            CommandPool pool = poolFactory.get();
            assert pool.getFlags().contains(CommandPool.Create.ResetCommandBuffer)
                    : "Temporary command pools must allow their buffers to be reset.";
            c = new Context(pool, generation);
            created.add(c);
        }
        contexts.set(c);
        return c;
    }

    /**
     * Temporary command pool of one thread, and the buffer allocated from it.
     */
    private static class Context {

        private final CommandPool pool;
        private final int generation;
        // null until first used, or after a failed submission left it in an unknown state
        private CommandBuffer cmd;

        private Context(CommandPool pool, int generation) {
            this.pool = pool;
            this.generation = generation;
        }

        private Session open() {
            if (cmd != null) {
                cmd.reset();
            } else {
                cmd = pool.allocate(CommandBuffer.Level.Primary);
            }
            cmd.beginRecording();
            return new Session(cmd, this);
        }

        /**
         * Submits the temporary buffer of a closing session, and waits for it to complete.
         */
        private void finish() {
            CommandBuffer submitting = cmd;
            // forgotten until it completes normally, so a failure never leaves it to be reused
            cmd = null;
            submitting.endRecording();
            submitting.submit();
            submitting.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
            cmd = submitting;
        }

    }

    /**
     * Command buffer the current thread records into until the session is closed.
     */
    public static final class Session implements AutoCloseable {

        private final Thread origin = Thread.currentThread();
        private final CommandBuffer cmd;
        private final Context temporary;
        private boolean closed = false;

        private Session(CommandBuffer cmd, Context temporary) {
            this.cmd = cmd;
            this.temporary = temporary;
            sessions.get().push(this);
        }

        /**
         * Returns the command buffer.
         *
         * @return command buffer to record into
         */
        public CommandBuffer get() {
            assert !closed : "Command session is closed.";
            return cmd;
        }

        /**
         * Tests whether the command buffer is temporary.
         *
         * @return true if this session records into a temporary command buffer, which it
         *         submits when closed
         */
        public boolean isTemporary() {
            return temporary != null;
        }

        /**
         * Closes this session. A temporary session submits its command buffer, and waits for it
         * to complete on the device. Does nothing if already closed.
         *
         * @throws IllegalStateException if closed on another thread than the one that opened it,
         *                               or before sessions opened after it
         */
        @Override
        public void close() {
            if (closed) {
                return;
            }
            if (Thread.currentThread() != origin) {
                throw new IllegalStateException("Command session closed on a thread that did not open it.");
            }
            Deque<Session> stack = sessions.get();
            if (stack.peek() != this) {
                throw new IllegalStateException("Command sessions closed out of order.");
            }
            stack.pop();
            closed = true;
            if (temporary != null) {
                temporary.finish();
            }
        }

    }

}
