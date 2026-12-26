package com.jme3.vulkan.material.shader;

import com.jme3.util.destruction.Destructable;

/**
 * One compiled shader stage, created by a graphics backend from the source of a
 * {@link com.jme3.vulkan.shadergen.Shader shader} stage through
 * {@link com.jme3.backend.Engine#createShaderModule(ShaderStage, String)}. Each backend
 * compiles the source into its own form, such as a SPIR-V module for Vulkan or a shader
 * object for OpenGL.
 */
public interface ShaderModule extends Destructable {

    /**
     * @return single stage this module runs in
     */
    ShaderStage getStage();

    /**
     * @return name of the function this module starts at
     */
    String getEntryPoint();

    /**
     * @return source this module was compiled from
     */
    String getSource();

}
