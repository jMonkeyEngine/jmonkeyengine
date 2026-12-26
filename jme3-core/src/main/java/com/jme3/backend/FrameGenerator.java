package com.jme3.backend;

/**
 * Creates the {@link LogicalFrame frame object} for each frame in flight of a
 * {@link FrameScheduler}. The scheduler calls the factory once per frame in flight when it is
 * {@link FrameScheduler#add(FrameGenerator) added}.
 *
 * <p>The factory is the central object shared by all its frames. The intended pattern is for the
 * implementation to hold the objects shared between frames in its fields, and to create instances
 * of a non-static inner class implementing {@link LogicalFrame}, which hold the objects of one
 * frame and reach the shared ones through the enclosing factory:</p>
 *
 * <pre>{@code
 * public class MyHook implements FrameFactory<MyHook.Frame> {
 *
 *     private final DescriptorPool pool = ...; // shared by every frame
 *
 *     public Frame createFrame(int index) {
 *         return new Frame();
 *     }
 *
 *     public class Frame implements LogicalFrame {
 *
 *         private final GpuBuffer uniforms = ...; // one per frame in flight
 *
 *         public void run(Engine engine, CommandBuffer cmd, float tpf) {
 *             // use uniforms and pool
 *         }
 *
 *     }
 *
 * }
 * }</pre>
 *
 * @param <F> type of frame object created
 */
@FunctionalInterface
public interface FrameGenerator<F extends LogicalFrame> {

    /**
     * Creates the frame object for the frame in flight at {@code index}. Frames are created in
     * index order.
     *
     * @param index index of the frame in flight, from 0 to the number of frames in flight minus one
     * @return new frame object
     */
    F createFrame(int index);

}
