package com.jme3.opengl;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Name of an OpenGL object that may be asked for off the engine's thread, as asset loaders do.
 * The object is created on the engine's thread: at once if constructed there, otherwise by a task
 * the engine runs before its next submission, or when its name is first needed there, whichever
 * comes first.
 * <p>
 * The creator is dropped once it has run, so it may reference the resource owning the name
 * without keeping it reachable from that resource's destroyer for longer than until then.
 */
final class GlName {

    private final GlEngine engine;
    // only touched on the engine's thread once published
    private IntSupplier creator;
    private boolean deleted = false;
    private volatile int value = 0;

    /**
     * @param engine engine whose thread creates and deletes the object
     * @param creator creates the object on the engine's thread, returning its name
     */
    GlName(GlEngine engine, IntSupplier creator) {
        this.engine = engine;
        this.creator = creator;
        if (engine.isGlThread()) {
            get();
        } else {
            engine.runOnGlThread(this::get);
        }
    }

    /**
     * Gets the name, creating the object if it is not yet. Called on the engine's thread unless
     * the object is known to exist.
     *
     * @return the name, or 0 once deleted
     * @throws IllegalStateException if the object must be created and this is not the engine's thread
     */
    int get() {
        int n = value;
        if (n == 0 && !deleted) {
            engine.checkGlThread();
            IntSupplier c = creator;
            creator = null;
            value = n = c.getAsInt();
        }
        return n;
    }

    /**
     * Deletes the object on the engine's thread, after any creation already queued. Can be
     * called from any thread.
     *
     * @param deleter deletes the object of the name given, which is 0 if it was never created
     */
    void delete(IntConsumer deleter) {
        engine.runOnGlThread(() -> {
            deleted = true;
            creator = null;
            int n = value;
            value = 0;
            deleter.accept(n);
        });
    }

}
