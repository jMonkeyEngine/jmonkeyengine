package com.jme3.vulkan.material.shader;

import com.jme3.vulkan.util.Flag;

import static org.lwjgl.vulkan.EXTMeshShader.VK_SHADER_STAGE_MESH_BIT_EXT;
import static org.lwjgl.vulkan.EXTMeshShader.VK_SHADER_STAGE_TASK_BIT_EXT;
import static org.lwjgl.vulkan.VK10.*;

public enum ShaderStage implements Flag<ShaderStage> {

    All(VK_SHADER_STAGE_ALL),
    AllGraphics(VK_SHADER_STAGE_ALL_GRAPHICS),
    Vertex(VK_SHADER_STAGE_VERTEX_BIT),
    Geometry(VK_SHADER_STAGE_GEOMETRY_BIT),
    TessellationEval(VK_SHADER_STAGE_TESSELLATION_EVALUATION_BIT),
    TessellationControl(VK_SHADER_STAGE_TESSELLATION_CONTROL_BIT),
    Fragment(VK_SHADER_STAGE_FRAGMENT_BIT),
    Compute(VK_SHADER_STAGE_COMPUTE_BIT),
    /** Amplification shader ({@code VK_EXT_mesh_shader}). */
    Task(VK_SHADER_STAGE_TASK_BIT_EXT),
    /** Mesh shader ({@code VK_EXT_mesh_shader}). */
    Mesh(VK_SHADER_STAGE_MESH_BIT_EXT);

    private final int vk;

    ShaderStage(int vk) {
        this.vk = vk;
    }

    @Override
    public int bits() {
        return vk;
    }

    public String getDirectiveName() {
        return "SHADER_STAGE_" + name().toUpperCase();
    }

}
