package com.jme3.shader;

import com.jme3.util.Flag;

/**
 * Shader pipeline stage; usable as a flag, where {@link #AllGraphics} and {@link #All} combine
 * several stages.
 */
public enum ShaderStage implements Flag<ShaderStage> {

    /** Vertex shader. */
    Vertex,
    /** Geometry shader. */
    Geometry,
    /** Tessellation evaluation shader. */
    TessellationEval,
    /** Tessellation control shader. */
    TessellationControl,
    /** Fragment shader. */
    Fragment,
    /** Compute shader. */
    Compute,
    /** Amplification shader ({@code VK_EXT_mesh_shader}). */
    Task,
    /** Mesh shader ({@code VK_EXT_mesh_shader}). */
    Mesh,
    /** Vertex, tessellation, geometry and fragment stages. */
    AllGraphics(0b11111),
    /** Every stage. */
    All(0b11111111);

    private final int bits;

    ShaderStage() {
        this.bits = 1 << ordinal();
    }

    ShaderStage(int bits) {
        this.bits = bits;
    }

    @Override
    public int bits() {
        return bits;
    }

    /**
     * Returns the name of the macro defined in code generated for this stage.
     *
     * @return macro name, e.g. {@code SHADER_STAGE_VERTEX}
     */
    public String getDirectiveName() {
        return "SHADER_STAGE_" + name().toUpperCase();
    }

}
