package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum PipelineBindPoint {

    Graphics,
    Compute;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getPipelineBindPointEnum(this);
    }

}
