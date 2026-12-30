package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * Kind of pipeline, which determines the commands it is used by.
 */
public enum PipelineBindPoint {

    /** Graphics pipeline, used by draw commands. */
    Graphics,
    /** Compute pipeline, used by dispatch commands. */
    Compute;

    /**
     * Returns the graphics API value of this bind point.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getPipelineBindPointEnum(this);
    }

}
