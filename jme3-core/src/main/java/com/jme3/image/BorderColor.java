package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

/**
 * Color read outside of an image with {@link AddressMode#ClampToBorder}.
 */
public enum BorderColor {

    /** Opaque black, for float formats. */
    FloatOpaqueBlack,
    /** Opaque white, for float formats. */
    FloatOpaqueWhite,
    /** Transparent black, for float formats. */
    FloatTransparentBlack,
    /** Opaque black, for integer formats. */
    IntOpaqueBlack,
    /** Opaque white, for integer formats. */
    IntOpaqueWhite,
    /** Transparent black, for integer formats. */
    IntTransparentBlack;

    /**
     * Returns the graphics API value of this color.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getBorderColorEnum(this);
    }

}
