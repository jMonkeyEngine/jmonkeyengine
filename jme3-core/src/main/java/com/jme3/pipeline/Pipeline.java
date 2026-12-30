package com.jme3.pipeline;

import com.jme3.commands.CommandBuffer;
import com.jme3.util.destruction.Destructable;

/**
 * A pipeline, created from a {@link PipelineLayout} and bound with {@link CommandBuffer#cmdBindPipeline}.
 */
public interface Pipeline extends Destructable {

    /**
     * Returns the graphics API handle.
     *
     * @return handle
     */
    long getHandle();

    /**
     * Returns the layout of the pipeline.
     *
     * @return layout
     */
    PipelineLayout getLayout();

    /**
     * Returns where the pipeline is bound.
     *
     * @return bind point
     */
    PipelineBindPoint getBindPoint();

    /**
     * Tests whether a state is dynamic.
     *
     * @param state dynamic state
     * @return true if {@code state} must be set on the command buffer instead of coming from the pipeline
     */
    boolean isDynamic(DynamicState state);

}
