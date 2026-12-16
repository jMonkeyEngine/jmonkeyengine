package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.material.shader.ShaderModule;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.material.shader.VulkanShaderModule;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Shader module of an OpenGL engine. The Vulkan GLSL source is compiled to SPIR-V with shaderc,
 * like for Vulkan, and kept: pipelines cross compile it to the context's GLSL with SPIRV-Cross
 * once the pipeline state (specialization constants and clip space convention) is known.
 */
public class GlShaderModule implements ShaderModule {

    private static final String ENTRY_POINT = "main";

    private final ShaderStage stage;
    private final String source;
    private final ByteBuffer spirv;
    private final ResourceLifecycle lifecycle;

    GlShaderModule(GlEngine engine, ShaderStage stage, String source) {
        if (Integer.bitCount(stage.bits()) != 1) {
            throw new IllegalArgumentException("Shader module must be for exactly one stage: " + stage);
        }
        this.stage = stage;
        this.source = source;
        this.spirv = VulkanShaderModule.compile(stage, source, stage.name() + " shader");
        ByteBuffer code = spirv;
        lifecycle = new ResourceLifecycle(this, () -> MemoryUtil.memFree(code));
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * @return SPIR-V code of the module, which must not be modified
     */
    public ByteBuffer getSpirv() {
        return spirv;
    }

    @Override
    public ShaderStage getStage() {
        return stage;
    }

    @Override
    public String getEntryPoint() {
        return ENTRY_POINT;
    }

    @Override
    public String getSource() {
        return source;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
