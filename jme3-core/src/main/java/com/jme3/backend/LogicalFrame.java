package com.jme3.backend;

import com.jme3.window.AppRunner;

/**
 * Objects and per-frame logic for one frame in flight, created by a {@link FrameGenerator}
 * {@link FrameScheduler#add(FrameGenerator) added} to a frame scheduler.
 */
public interface LogicalFrame {

    /**
     * Runs this frame. Called once each time the scheduler runs a frame while this is the frame
     * object for the current frame in flight.
     *
     * @param engine engine of the scheduler
     * @param runner application runner managing the update loop
     */
    void run(Engine engine, AppRunner runner);

}
