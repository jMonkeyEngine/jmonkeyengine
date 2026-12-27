package com.jme3.vulkan.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum DynamicState {

    ViewPort,
    Scissor,
    LineWidth,
    DepthBias,
    BlendConstants,
    DepthBounds,
    DepthBoundsTest,
    CompareMask,
    WriteMask,
    StencilReference,
    CullMode,
    PrimitiveRestart,
    DepthTest,
    DepthWrite,
    RasterizerDiscard,
    StencilTest,
    DepthCompare,
    DepthBiasEnabled,
    Topology;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getDynamicStateEnum(this);
    }

}
