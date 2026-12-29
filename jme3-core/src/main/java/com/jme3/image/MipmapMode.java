package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

/**
 * Filter used between mip levels.
 */
public enum MipmapMode {

    /** Linear interpolation between mip levels. */
    Linear,
    /** Nearest mip level. */
    Nearest;

    /**
     * Returns the graphics API value of this mode.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getMipmapModeEnum(this);
    }

}
