package com.jme3.vulkan.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum LogicOp {

    Copy,
    And,
    Or,
    None,
    Clear,
    AndInverted,
    AndReverse,
    CopyInverted,
    Equivalent,
    Invert,
    Nand,
    Nor,
    OrInverted,
    OrReverse,
    Set,
    Xor;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getLogicOpEnum(this);
    }

}
