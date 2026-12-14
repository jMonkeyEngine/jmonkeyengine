package com.jme3.backend;

import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.window.AppRunner;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Runs {@link LogicalFrame}s with a fixed number of frames in flight.
 *
 * <p>The scheduler owns the {@link FrameCycle}. For each {@link FrameGenerator}
 * added, it creates one frame per slot of the cycle, each with its own
 * primary command buffer. Every call to {@link #runFrame(float)} advances
 * the cycle and runs the current slot's frame of every factory, in the order
 * the factories were added.</p>
 *
 * <p>Frames are responsible for waiting until their slot's previous
 * submission has completed before reusing its resources, for example with a
 * fence; the cycle assumes this when it marks old frames as completed.</p>
 *
 * <p>All methods must be called from the thread that runs the frames.</p>
 */
public class FrameScheduler {

    /**
     * The frames created by one factory, one per slot, with their command buffers.
     */
    private static class FrameSet {

        final FrameGenerator<?> factory;
        final LogicalFrame[] frames;

        FrameSet(FrameGenerator<?> factory, LogicalFrame[] frames) {
            this.factory = factory;
            this.frames = frames;
        }

    }

    private final Engine engine;
    private final FrameCycle cycle;
    private final List<FrameSet> frameSets = new ArrayList<>();

    /**
     * @param engine the engine passed to the frames, and used to allocate their command buffers
     * @param framesInFlight the number of frames that may be in flight at once
     */
    public FrameScheduler(Engine engine, int framesInFlight) {
        this.engine = engine;
        this.cycle = new FrameCycle(framesInFlight);
    }

    /**
     * Creates one frame per slot with the factory, and runs them from the
     * next call to {@link #runFrame(float)}.
     *
     * @param factory creates the frame for each slot index
     */
    public void add(FrameGenerator<?> factory) {
        LogicalFrame[] frames = new LogicalFrame[cycle.count()];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = factory.createFrame(i);
        }
        frameSets.add(new FrameSet(factory, frames));
    }

    /**
     * Stops running the frames created by the factory. Their resources are
     * not destroyed, since the frames own them; the command buffers are
     * released when the scheduler is destroyed.
     *
     * @param factory the factory passed to {@link #add(FrameGenerator)}
     * @return true if the factory was added
     */
    public boolean remove(FrameGenerator<?> factory) {
        for (Iterator<FrameSet> it = frameSets.iterator(); it.hasNext(); ) {
            if (it.next().factory == factory) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    /**
     * Advances the cycle to the next slot and runs that slot's frame of every
     * factory, each with its own command buffer.
     *
     * @param runner app runner managing the update loop
     */
    public void runFrame(AppRunner runner) {
        cycle.advance();
        int slot = cycle.current();
        for (FrameSet set : frameSets) {
            set.frames[slot].run(engine, runner);
        }
    }

    /**
     * Returns the cycle of frames in flight, for resources that keep one copy
     * per slot.
     *
     * @return the frame cycle
     */
    public FrameCycle getCycle() {
        return cycle;
    }

    /**
     * Stops running all frames, and destroys the command buffers allocated
     * for them. Must be called before the engine's device is destroyed, and
     * only once the frames' submissions have completed.
     */
    public void destroy() {
        frameSets.clear();
    }

}
