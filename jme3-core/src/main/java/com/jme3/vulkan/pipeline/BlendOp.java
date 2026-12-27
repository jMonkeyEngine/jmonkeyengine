package com.jme3.vulkan.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum BlendOp {

    Add,
    Min,
    Max,
    Subtract,
    ReverseSubtract;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getBlendOpEnum(this);
    }

}
