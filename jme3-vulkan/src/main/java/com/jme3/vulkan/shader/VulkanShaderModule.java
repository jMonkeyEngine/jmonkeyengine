package com.jme3.vulkan.shader;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.shader.ShaderModule;
import com.jme3.shader.ShaderStage;
import com.jme3.shader.shaderc.ShadercCompiler;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkSpecializationInfo;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link ShaderModule}: GLSL source compiled to SPIR-V with shaderc and loaded into a
 * {@code VkShaderModule}. The module lives until it or its device is destroyed, since pipelines
 * may be created from it at any time.
 */
public class VulkanShaderModule implements ShaderModule {

    private static final String ENTRY_POINT = ShadercCompiler.ENTRY_POINT;

    private final ShaderStage stage;
    private final String source;
    private final long handle;
    private final ResourceLifecycle lifecycle;

    /**
     * Compiles {@code source} and creates a shader module from it.
     *
     * @param device device to create the module on
     * @param stage single stage the module runs in
     * @param source GLSL source with a {@code main} entry point
     * @param name name used to identify the source in compile errors
     * @throws IllegalArgumentException if {@code stage} is not a single stage
     * @throws RuntimeException if {@code source} fails to compile
     */
    public VulkanShaderModule(LogicalDevice<?> device, ShaderStage stage, String source, String name) {
        if (Integer.bitCount(stage.bits()) != 1) {
            throw new IllegalArgumentException("Shader module must be for exactly one stage: " + stage);
        }
        this.stage = stage;
        this.source = source;
        ByteBuffer spirv = ShaderModule.compile(stage, source, name);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkShaderModuleCreateInfo create = VkShaderModuleCreateInfo.calloc(stack)
                    .sType$Default()
                    .pCode(spirv);
            LongBuffer idBuf = stack.mallocLong(1);
            check(vkCreateShaderModule(device.getHandle(), create, null, idBuf),
                    "Failed to create shader module.");
            handle = idBuf.get(0);
        } finally {
            MemoryUtil.memFree(spirv);
        }
        // the destroyer must not reference this, or the leak backstop could never see it
        VkDevice deviceHandle = device.getHandle();
        long h = handle;
        lifecycle = new ResourceLifecycle(this, () -> vkDestroyShaderModule(deviceHandle, h, null));
        device.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Fills {@code info} with the pipeline stage running this module's entry point.
     *
     * @param stack stack to allocate on
     * @param info stage info to fill
     * @param specialization values of the stage's specialization constants, or null to keep their defaults
     */
    public void fill(MemoryStack stack, VkPipelineShaderStageCreateInfo info, VkSpecializationInfo specialization) {
        info.sType$Default()
                .stage(VulkanEnums.instance.getShaderStageFlag(stage))
                .module(handle)
                .pName(stack.UTF8(ENTRY_POINT))
                .pSpecializationInfo(specialization);
    }

    /**
     * Returns the shader module handle.
     *
     * @return {@code VkShaderModule} handle
     */
    public long getHandle() {
        return handle;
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
