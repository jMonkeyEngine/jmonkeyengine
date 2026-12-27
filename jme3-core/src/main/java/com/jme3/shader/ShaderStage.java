package com.jme3.shader;

import com.jme3.vulkan.util.Flag;

public enum ShaderStage implements Flag<ShaderStage> {

    Vertex,
    Geometry,
    TessellationEval,
    TessellationControl,
    Fragment,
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

    public String getDirectiveName() {
        return "SHADER_STAGE_" + name().toUpperCase();
    }

}
