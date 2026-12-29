package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Vertex winding that makes a polygon front facing.
 */
public enum FaceWinding {

    /** Clockwise. */
    Clockwise,
    /** Counter-clockwise. */
    CounterClockwise;

    /**
     * Returns the graphics API value of this winding.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getFaceWindingEnum(this);
    }

}
