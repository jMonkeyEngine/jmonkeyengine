package com.jme3.util.destruction;

import java.lang.ref.PhantomReference;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Phantomly references an object to execute destruction logic when
 * that object is reclaimed by the garbage collector.
 */
public abstract class Destructor extends PhantomReference<Object> {

    private static final Set<Destructor> DESTRUCTORS = new HashSet<>();

    /** Destructor that does nothing. */
    public static final Destructor NULL = new Destructor() {
        @Override
        public void destroy() {}
        @Override
        protected void runDestroy() {}
        @Override
        public Destructor addDependent(Destructor destructor) {
            return destructor;
        }
    };

    /**
     * Destroys every live destructor.
     */
    public static void destroyAll() {
        Collection<Destructor> toDestroy = new ArrayList<>(DESTRUCTORS);
        for (Destructor h : toDestroy) {
            h.destroy();
        }
    }

    private final AtomicBoolean alive = new AtomicBoolean(true);
    private final Collection<Destructor> dependents = new ArrayList<>(0);

    /**
     * Creates a destructor for an object.
     *
     * @param referent object whose resources are destroyed
     */
    public Destructor(Object referent) {
        super(referent, null);
        DESTRUCTORS.add(this);
    }

    private Destructor() {
        super(DESTRUCTORS, null);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }

    @Override
    public boolean enqueue() {
        boolean result = super.enqueue();
        destroy();
        return result;
    }

    /**
     * Destroys the dependents, then runs this destructor, once only.
     */
    public void destroy() {
        if (alive.getAndSet(false)) {
            for (Destructor d : dependents) {
                d.destroy();
            }
            runDestroy();
            DESTRUCTORS.remove(this);
        }
    }

    /**
     * Releases the resources.
     */
    protected abstract void runDestroy();

    /**
     * Adds a destructor that is destroyed before this one.
     *
     * @param destructor dependent
     * @return this
     */
    public Destructor addDependent(Destructor destructor) {
        dependents.add(destructor);
        return this;
    }

    /**
     * Tests whether this has not been destroyed yet.
     *
     * @return true if alive
     */
    public boolean isAlive() {
        return alive.get();
    }

    /**
     * Creates a destructor running a task.
     *
     * @param referent object whose resources are destroyed
     * @param destroy task releasing the resources
     * @return destructor
     */
    public static Destructor run(Object referent, Runnable destroy) {
        return new RunDestructorImpl(referent, destroy);
    }

    private static class RunDestructorImpl extends Destructor {

        private final Runnable destroy;

        public RunDestructorImpl(Object referent, Runnable destroy) {
            super(referent);
            this.destroy = destroy;
        }

        @Override
        protected void runDestroy() {
            destroy.run();
        }

    }

}
