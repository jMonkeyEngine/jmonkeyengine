package com.jme3.vulkan.pipeline;

import com.jme3.formats.EnumInterpreter;

public enum BlendFactor {

    Zero,
    One,
    ConstantColor,
    ConstantAlpha,
    DstColor,
    DstAlpha,
    OneMinusConstantColor,
    OneMinusConstantAlpha,
    OneMinusDstColor,
    OneMinusDstAlpha,
    OneMinusSrcColor,
    OneMinusSrcAlpha,
    OneMinusSrc1Color,
    OneMinusSrc1Alpha,
    SrcColor,
    SrcAlpha,
    Src1Color,
    Src1Alpha,
    SrcAlphaSaturate;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getBlendFactorEnum(this);
    }

}
