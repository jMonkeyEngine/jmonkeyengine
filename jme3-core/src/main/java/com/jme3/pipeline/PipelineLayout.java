package com.jme3.pipeline;

import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.material.PipelineKey;
import com.jme3.shader.ShaderModule;
import com.jme3.util.destruction.Destructable;

import java.util.Collection;
import java.util.List;

/**
 * The descriptor set layouts and push constant ranges a pipeline is created against, created by
 * {@link com.jme3.backend.Engine#createPipelineLayout(List, List)}. Immutable once created.
 * <p>
 * Pipelines are created from their layout with
 * {@link #createGraphicsPipeline(Collection, PipelineKey)}, so that each graphics backend creates
 * its own kind of pipeline. A pipeline depends on its layout: destroying the layout (or the
 * engine) destroys the pipeline.
 */
public interface PipelineLayout extends Destructable {

    /**
     * Returns the graphics API handle.
     *
     * @return native layout handle, or 0 if the graphics API has no such object
     */
    long getHandle();

    /**
     * Returns the descriptor set layouts.
     *
     * @return descriptor set layouts, indexed by set number
     */
    List<DescriptorSetLayout> getSetLayouts();

    /**
     * Returns the layout of a descriptor set.
     *
     * @param set set number
     * @return set layout
     */
    default DescriptorSetLayout getSetLayout(int set) {
        return getSetLayouts().get(set);
    }

    /**
     * Returns the push constant ranges.
     *
     * @return push constant ranges, in the order given
     */
    List<PushConstantRange> getPushConstantRanges();

    /**
     * Creates a graphics pipeline against this layout.
     *
     * @param shaders shader modules created by the same engine as this layout, at most one per
     *                stage, including a vertex stage
     * @param key fixed-function state, attachment formats and specialization constants; not
     *            referenced after creation
     * @return the pipeline, destroyed along with this layout
     * @throws IllegalArgumentException if this layout's push constant ranges don't match
     *                                  {@code key}'s, or {@code shaders} has no vertex stage, two of
     *                                  one stage, or a module of another engine
     */
    Pipeline createGraphicsPipeline(Collection<? extends ShaderModule> shaders, PipelineKey key);

}
