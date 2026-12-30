package com.jme3.shader;

import com.jme3.shader.shaderc.ShadercCompiler;
import com.jme3.util.destruction.Destructable;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * One compiled shader stage, created by a graphics backend from the source of a
 * {@link Shader shader} stage through
 * {@link com.jme3.backend.Engine#createShaderModule(ShaderStage, String)}. Each backend
 * compiles the source into its own form, such as a SPIR-V module for Vulkan or a shader
 * object for OpenGL.
 */
public interface ShaderModule extends Destructable {

    /**
     * Compiles Vulkan GLSL {@code source} to SPIR-V with shaderc.
     *
     * @param stage stage the source is for
     * @param source Vulkan GLSL source
     * @param name name of the source, for messages
     * @return SPIR-V code, allocated with {@link MemoryUtil#memAlloc(int)}; the caller frees it
     * @see ShadercCompiler#compile(ShaderStage, String, String)
     */
    static ByteBuffer compile(ShaderStage stage, String source, String name) {
        return ShadercCompiler.compile(stage, source, name);
    }

    /**
     * Returns the stage.
     *
     * @return single stage this module runs in
     */
    ShaderStage getStage();

    /**
     * Returns the entry point name.
     *
     * @return name of the function this module starts at
     */
    String getEntryPoint();

    /**
     * Returns the source.
     *
     * @return source this module was compiled from
     */
    String getSource();

}
