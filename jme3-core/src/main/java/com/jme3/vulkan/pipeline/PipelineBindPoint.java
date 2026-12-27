package com.jme3.vulkan.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum PipelineBindPoint {

    Graphics,
    Compute;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getPipelineBindPointEnum(this);
    }

}
