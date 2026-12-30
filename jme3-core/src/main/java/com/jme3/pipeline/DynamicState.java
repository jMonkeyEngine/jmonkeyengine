package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Pipeline state that is set on the command buffer instead of being baked into the pipeline.
 */
public enum DynamicState {

    /** Viewport. */
    ViewPort,
    /** Scissor rectangle. */
    Scissor,
    /** Line width. */
    LineWidth,
    /** Depth bias values. */
    DepthBias,
    /** Blend constants. */
    BlendConstants,
    /** Depth bounds. */
    DepthBounds,
    /** Whether the depth bounds test is enabled. */
    DepthBoundsTest,
    /** Stencil compare mask. */
    CompareMask,
    /** Stencil write mask. */
    WriteMask,
    /** Stencil reference value. */
    StencilReference,
    /** Cull mode. */
    CullMode,
    /** Whether primitive restart is enabled. */
    PrimitiveRestart,
    /** Whether the depth test is enabled. */
    DepthTest,
    /** Whether depth writes are enabled. */
    DepthWrite,
    /** Whether rasterizer discard is enabled. */
    RasterizerDiscard,
    /** Whether the stencil test is enabled. */
    StencilTest,
    /** Depth compare operation. */
    DepthCompare,
    /** Whether depth bias is enabled. */
    DepthBiasEnabled,
    /** Primitive topology. */
    Topology;

    /**
     * Returns the graphics API value of this state.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getDynamicStateEnum(this);
    }

}
