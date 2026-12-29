package com.jme3.mesh;

import com.jme3.formats.EnumInterpreter;

/**
 * How often a vertex buffer advances to its next element.
 */
public enum InputRate {

    /** Advances once per vertex. */
    Vertex,
    /** Advances once per instance. */
    Instance;

    /**
     * Translates this rate to an API value.
     *
     * @param interpreter API interpreter
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getInputRateEnum(this);
    }

}
