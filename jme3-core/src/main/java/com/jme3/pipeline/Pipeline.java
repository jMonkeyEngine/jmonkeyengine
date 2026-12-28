package com.jme3.pipeline;

import com.jme3.commands.CommandBuffer;
import com.jme3.util.destruction.Destructable;

/**
 * A pipeline, created from a {@link PipelineLayout} and bound with {@link CommandBuffer#cmdBindPipeline}.
 */
public interface Pipeline extends Destructable {

    long getHandle();

    PipelineLayout getLayout();

    PipelineBindPoint getBindPoint();

    /**
     * @param state dynamic state
     * @return true if {@code state} must be set on the command buffer instead of coming from the pipeline
     */
    boolean isDynamic(DynamicState state);

}
