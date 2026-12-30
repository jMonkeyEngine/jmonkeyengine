package com.jme3.pipeline;

/**
 * Operation applied to the stored stencil value.
 */
public enum StencilOp {

    /** Decrements, stopping at 0. */
    DecrementClamped,
    /** Decrements, wrapping to the maximum. */
    DecrementWrapped,
    /** Increments, stopping at the maximum. */
    IncrementClamped,
    /** Increments, wrapping to 0. */
    IncrementWrapped,
    /** Inverts the bits. */
    Invert,
    /** Keeps the value. */
    Keep,
    /** Replaces the value with the reference. */
    Replace,
    /** Sets the value to 0. */
    Zero,

}
