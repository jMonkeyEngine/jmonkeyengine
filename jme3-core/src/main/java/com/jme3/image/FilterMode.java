package com.jme3.image;

import com.jme3.formats.EnumInterpreter;

/**
 * Filter used when sampling between texels.
 */
public enum FilterMode {

    /** Linear interpolation between texels. */
    Linear,
    /** Nearest texel. */
    Nearest;

    /**
     * Returns the graphics API value of this filter.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getFilterModeEnum(this);
    }

}
