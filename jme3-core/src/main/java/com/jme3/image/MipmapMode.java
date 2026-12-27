package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

public enum MipmapMode {

    Linear, Nearest;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getMipmapModeEnum(this);
    }

}
