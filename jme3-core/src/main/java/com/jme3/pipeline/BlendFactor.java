package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Factor a source or destination value is multiplied by when blending.
 */
public enum BlendFactor {

    /** 0. */
    Zero,
    /** 1. */
    One,
    /** The constant blend color. */
    ConstantColor,
    /** The constant blend alpha. */
    ConstantAlpha,
    /** The destination color. */
    DstColor,
    /** The destination alpha. */
    DstAlpha,
    /** 1 minus the constant blend color. */
    OneMinusConstantColor,
    /** 1 minus the constant blend alpha. */
    OneMinusConstantAlpha,
    /** 1 minus the destination color. */
    OneMinusDstColor,
    /** 1 minus the destination alpha. */
    OneMinusDstAlpha,
    /** 1 minus the source color. */
    OneMinusSrcColor,
    /** 1 minus the source alpha. */
    OneMinusSrcAlpha,
    /** 1 minus the second source color, for dual-source blending. */
    OneMinusSrc1Color,
    /** 1 minus the second source alpha, for dual-source blending. */
    OneMinusSrc1Alpha,
    /** The source color. */
    SrcColor,
    /** The source alpha. */
    SrcAlpha,
    /** The second source color, for dual-source blending. */
    Src1Color,
    /** The second source alpha, for dual-source blending. */
    Src1Alpha,
    /** The smaller of the source alpha and 1 minus the destination alpha. */
    SrcAlphaSaturate;

    /**
     * Returns the graphics API value of this factor.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getBlendFactorEnum(this);
    }

}
