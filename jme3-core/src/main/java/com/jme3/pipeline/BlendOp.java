package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Operation combining the weighted source and destination when blending.
 */
public enum BlendOp {

    /** Source plus destination. */
    Add,
    /** Minimum of source and destination. */
    Min,
    /** Maximum of source and destination. */
    Max,
    /** Source minus destination. */
    Subtract,
    /** Destination minus source. */
    ReverseSubtract;

    /**
     * Returns the graphics API value of this operation.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getBlendOpEnum(this);
    }

}
