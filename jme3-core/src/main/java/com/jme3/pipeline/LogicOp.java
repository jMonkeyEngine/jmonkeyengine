package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Bitwise operation combining a fragment's color with the attachment's, replacing blending.
 */
public enum LogicOp {

    /** Source. */
    Copy,
    /** Source AND destination. */
    And,
    /** Source OR destination. */
    Or,
    /** Destination, unchanged. */
    None,
    /** All zeros. */
    Clear,
    /** NOT source AND destination. */
    AndInverted,
    /** Source AND NOT destination. */
    AndReverse,
    /** NOT source. */
    CopyInverted,
    /** NOT (source XOR destination). */
    Equivalent,
    /** NOT destination. */
    Invert,
    /** NOT (source AND destination). */
    Nand,
    /** NOT (source OR destination). */
    Nor,
    /** NOT source OR destination. */
    OrInverted,
    /** Source OR NOT destination. */
    OrReverse,
    /** All ones. */
    Set,
    /** Source XOR destination. */
    Xor;

    /**
     * Returns the graphics API value of this operation.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getLogicOpEnum(this);
    }

}
