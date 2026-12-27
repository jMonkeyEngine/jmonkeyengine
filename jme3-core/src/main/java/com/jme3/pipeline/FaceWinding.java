package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum FaceWinding {

    Clockwise,
    CounterClockwise;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getFaceWindingEnum(this);
    }

}
