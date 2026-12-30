package com.jme3.shader.shaderc;

import com.jme3.formats.EnumInterpreter;

/**
 * Shader stage, as Shaderc names it.
 */
public enum ShaderType {

    /** Vertex shader. */
    Vertex,
    /** Fragment shader. */
    Fragment,
    /** Tessellation evaluation shader. */
    TessellationEval,
    /** Tessellation control shader. */
    TessellationControl,
    /** Geometry shader. */
    Geometry,
    /** Compute shader. */
    Compute;

    /**
     * Translates this type to an API value.
     *
     * @param interpreter API interpreter
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getShaderTypeEnum(this);
    }

}
