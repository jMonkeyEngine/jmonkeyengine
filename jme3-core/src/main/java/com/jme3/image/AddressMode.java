package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

public enum AddressMode {

    ClampToBorder,
    ClampToEdge,
    Repeat,
    MirroredRepeat;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getAddressModeEnum(this);
    }

}
