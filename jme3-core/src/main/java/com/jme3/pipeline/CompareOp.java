package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Comparison of a new value against a stored one, for depth and stencil tests and depth samplers.
 */
public enum CompareOp {

    /** Passes if the new value is less than or equal to the stored value. */
    LessOrEqual,
    /** Always passes. */
    Always,
    /** Passes if the values are equal. */
    Equal,
    /** Passes if the new value is greater. */
    Greater,
    /** Passes if the new value is less. */
    Less,
    /** Passes if the new value is greater than or equal to the stored value. */
    GreaterOrEqual,
    /** Never passes. */
    Never,
    /** Passes if the values differ. */
    NotEqual;

    /**
     * Returns the graphics API value of this operation.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getCompareOpEnum(this);
    }

}
