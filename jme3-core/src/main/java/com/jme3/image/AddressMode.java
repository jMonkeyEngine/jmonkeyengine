package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

/**
 * How texture coordinates outside of [0, 1] are resolved.
 */
public enum AddressMode {

    /** Coordinates outside the image read the {@link BorderColor border color}. */
    ClampToBorder,
    /** Coordinates are clamped to the edge texels. */
    ClampToEdge,
    /** The image repeats. */
    Repeat,
    /** The image repeats, mirrored on every other repetition. */
    MirroredRepeat;

    /**
     * Returns the graphics API value of this mode.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getAddressModeEnum(this);
    }

}
