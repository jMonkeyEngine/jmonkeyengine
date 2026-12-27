package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum PolygonMode {

    Fill,
    Line,
    Point;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getPolygonModeEnum(this);
    }

}
