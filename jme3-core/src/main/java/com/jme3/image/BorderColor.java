package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

public enum BorderColor {

    FloatOpaqueBlack,
    FloatOpaqueWhite,
    FloatTransparentBlack,
    IntOpaqueBlack,
    IntOpaqueWhite,
    IntTransparentBlack;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getBorderColorEnum(this);
    }

}
