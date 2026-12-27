package com.jme3.vulkan.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum CompareOp {

    LessOrEqual,
    Always,
    Equal,
    Greater,
    Less,
    GreaterOrEqual,
    Never,
    NotEqual;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getCompareOpEnum(this);
    }

}
