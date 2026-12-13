package com.jme3.backend;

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
     * @param tpf time per frame
     */
    void run(Engine engine, float tpf);

}
