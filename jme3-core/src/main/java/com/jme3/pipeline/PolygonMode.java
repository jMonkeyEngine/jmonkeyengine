package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * How polygons are rasterized.
 */
public enum PolygonMode {

    /** Filled. */
    Fill,
    /** Edges only. */
    Line,
    /** Vertices only. */
    Point;

    /**
     * Returns the graphics API value of this mode.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getPolygonModeEnum(this);
    }

}
