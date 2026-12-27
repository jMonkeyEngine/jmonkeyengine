package com.jme3.mesh;

import com.jme3.formats.EnumInterpreter;

public enum InputRate {

    Vertex, Instance;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getInputRateEnum(this);
    }

}
