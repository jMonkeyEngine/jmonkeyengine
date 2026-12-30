package com.jme3.shader.shaderc;

import com.jme3.shader.ShaderStage;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;

import java.nio.ByteBuffer;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * Compiles the Vulkan GLSL source of shader stages to SPIR-V with shaderc. Backends turn the
 * SPIR-V into their own form, e.g. a {@code VkShaderModule} for Vulkan, or GLSL cross compiled
 * with SPIRV-Cross for OpenGL.
 */
public final class ShadercCompiler {

    private static final Logger logger = Logger.getLogger(ShadercCompiler.class.getName());

    /**
     * Name of the function compiled shader stages start at.
     */
    public static final String ENTRY_POINT = "main";

    private static Compiler compiler;

    private ShadercCompiler() {}

    /**
     * Compiles Vulkan GLSL {@code source} to SPIR-V.
     *
     * @param stage single stage the source is for
     * @param source Vulkan GLSL source with an {@value #ENTRY_POINT} entry point
     * @param name name of the source, for messages
     * @return SPIR-V code, allocated with {@link MemoryUtil#memAlloc(int)}; the caller frees it
     * @throws IllegalArgumentException if {@code stage} is not a single stage
     * @throws RuntimeException if {@code source} fails to compile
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
                    logger.log(Level.SEVERE, "Bad compile of {0}:\n{1}", new Object[]{name, numberLines(source)});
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
     *
     * @param source source code
     * @return numbered source
     */
    public static String numberLines(String source) {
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
