package com.jme3.vulkan.material.shader;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.shader.ShaderModule;
import com.jme3.shader.ShaderStage;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.devices.LogicalDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkSpecializationInfo;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.util.logging.Level;
import java.util.logging.Logger;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.system.MemoryUtil.NULL;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan {@link ShaderModule}: GLSL source compiled to SPIR-V with shaderc and loaded into a
 * {@code VkShaderModule}. The module lives until it or its device is destroyed, since pipelines
 * may be created from it at any time.
 */
public class VulkanShaderModule implements ShaderModule {

    private static final Logger logger = Logger.getLogger(VulkanShaderModule.class.getName());
    private static final String ENTRY_POINT = "main";

    private static Compiler compiler;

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
        ByteBuffer spirv = compile(stage, source, name);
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
     * Compiles GLSL {@code source} to SPIR-V for Vulkan.
     *
     * @return SPIR-V code, allocated with {@link MemoryUtil#memAlloc(int)}
     */
    /**
     * Compiles Vulkan GLSL {@code source} to SPIR-V with shaderc.
     *
     * @param stage stage the source is for
     * @param source Vulkan GLSL source
     * @param name name of the source, for messages
     * @return SPIR-V code, allocated with {@link MemoryUtil#memAlloc(int)}; the caller frees it
     */
    public static ByteBuffer compile(ShaderStage stage, String source, String name) {
        long options = Shaderc.shaderc_compile_options_initialize();
        try {
            if (stage == ShaderStage.Task || stage == ShaderStage.Mesh) {
                // VK_EXT_mesh_shader requires SPIR-V 1.4, which Vulkan 1.2 guarantees
                Shaderc.shaderc_compile_options_set_target_env(options,
                        Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_2);
            }
            long result = Shaderc.shaderc_compile_into_spv(getCompiler(), source,
                    getShadercKind(stage), name, ENTRY_POINT, options);
            try {
                if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                    logger.log(Level.SEVERE, "Bad compile of {0}:\n{1}",
                            new Object[]{name, numberLines(source)});
                    throw new RuntimeException("Failed to compile " + name + ":\n"
                            + Shaderc.shaderc_result_get_error_message(result));
                }
                long warnings = Shaderc.shaderc_result_get_num_warnings(result);
                if (warnings > 0) {
                    logger.log(Level.WARNING, "Compiled {0} with {1} warning(s):\n{2}",
                            new Object[]{name, warnings, Shaderc.shaderc_result_get_error_message(result)});
                }
                // the result owns its bytes, so they are copied out before it is released
                ByteBuffer bytes = Shaderc.shaderc_result_get_bytes(result);
                ByteBuffer spirv = MemoryUtil.memAlloc(bytes.remaining());
                MemoryUtil.memCopy(bytes, spirv);
                return spirv;
            } finally {
                Shaderc.shaderc_result_release(result);
            }
        } finally {
            Shaderc.shaderc_compile_options_release(options);
        }
    }

    /**
     * Prefixes each line of {@code source} with its line number, to match compile errors to.
     */
    private static String numberLines(String source) {
        StringBuilder numbered = new StringBuilder();
        String[] lines = source.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            numbered.append(String.format("%4d  ", i + 1)).append(lines[i]).append('\n');
        }
        return numbered.toString();
    }

    private static int getShadercKind(ShaderStage stage) {
        switch (stage) {
            case Vertex: return Shaderc.shaderc_vertex_shader;
            case Fragment: return Shaderc.shaderc_fragment_shader;
            case Geometry: return Shaderc.shaderc_geometry_shader;
            case TessellationControl: return Shaderc.shaderc_tess_control_shader;
            case TessellationEval: return Shaderc.shaderc_tess_evaluation_shader;
            case Compute: return Shaderc.shaderc_compute_shader;
            case Task: return Shaderc.shaderc_task_shader;
            case Mesh: return Shaderc.shaderc_mesh_shader;
        }
        throw new IllegalArgumentException("Shader module must be for exactly one stage: " + stage);
    }

    private static synchronized long getCompiler() {
        if (compiler == null) {
            compiler = new Compiler();
        }
        return compiler.getHandle();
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

    private static class Compiler implements Destructable {

        private final ResourceLifecycle lifecycle;
        private final long handle;

        private Compiler() {
            handle = Shaderc.shaderc_compiler_initialize();
            if (handle == NULL) {
                throw new NullPointerException("Unable to initialize Shaderc compiler.");
            }
            lifecycle = new ResourceLifecycle(this, () -> Shaderc.shaderc_compiler_release(handle));
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            return lifecycle;
        }

        public long getHandle() {
            return handle;
        }

    }

}
