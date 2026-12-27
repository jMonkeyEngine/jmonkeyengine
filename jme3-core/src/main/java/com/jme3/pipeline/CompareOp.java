package com.jme3.pipeline;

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
