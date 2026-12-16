package com.jme3.opengl;

import com.jme3.vulkan.material.shader.ShaderStage;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.spvc.SpvcReflectedResource;
import org.lwjgl.util.spvc.SpvcSpecializationConstant;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.*;

import static org.lwjgl.util.spvc.Spv.*;
import static org.lwjgl.util.spvc.Spvc.*;

/**
 * Cross compiles the SPIR-V of a shader module to GLSL for an OpenGL context with SPIRV-Cross,
 * renaming resources so OpenGL can find them by name:
 * <ul>
 *     <li>uniform buffer {@code set}/{@code binding}: block {@code jme_S<set>_B<binding>},
 *     instance {@code jme_s<set>_b<binding>};</li>
 *     <li>storage buffer: block {@code jme_SS<set>_B<binding>}, instance {@code jme_ss<set>_b<binding>};</li>
 *     <li>combined image sampler: {@code jme_t<set>_b<binding>};</li>
 *     <li>storage image: {@code jme_i<set>_b<binding>};</li>
 *     <li>push constants: plain uniform struct {@code jme_pc} of type {@code jme_PC};</li>
 *     <li>vertex inputs: {@code jme_attr<location>}; varyings: {@code jme_v<location>};
 *     fragment outputs: {@code jme_out<location>};</li>
 *     <li>struct members: {@code m<index>}.</li>
 * </ul>
 * Binding decorations are removed: programs assign binding points after linking.
 */
final class GlslCross {

    private GlslCross() {}

    /**
     * How to cross compile.
     */
    static final class Options {

        int glslVersion;
        /** Negate clip space y, for the last stage before rasterization. */
        boolean flipY;
        /** Map clip space z from [0, w] to [-w, w], for the last stage before rasterization. */
        boolean fixupDepth;
        /** Emit uniform buffers as plain uniforms. */
        boolean plainUniformBuffers;
        /** Specialization constant values by constant id. */
        Map<Integer, Integer> specialization = Collections.emptyMap();

    }

    /**
     * Kind of a resource the shader uses.
     */
    enum ResourceKind {
        UniformBuffer, StorageBuffer, Texture, Image
    }

    /**
     * Resource the shader uses, and the name it has in the GLSL.
     */
    static final class Resource {

        final ResourceKind kind;
        final int set, binding, arraySize;
        /** Name of the block for buffers, otherwise of the uniform. */
        final String glName;

        Resource(ResourceKind kind, int set, int binding, int arraySize, String glName) {
            this.kind = kind;
            this.set = set;
            this.binding = binding;
            this.arraySize = arraySize;
            this.glName = glName;
        }

    }

    /**
     * Basic type member of a plain uniform struct, at an offset into the data it is read from.
     */
    static final class Leaf {

        final String name;
        final int offset, baseType, vecSize, columns, matrixStride;

        Leaf(String name, int offset, int baseType, int vecSize, int columns, int matrixStride) {
            this.name = name;
            this.offset = offset;
            this.baseType = baseType;
            this.vecSize = vecSize;
            this.columns = columns;
            this.matrixStride = matrixStride;
        }

    }

    /**
     * Cross compiled shader.
     */
    static final class Result {

        String glsl;
        final List<Resource> resources = new ArrayList<>();
        final List<Leaf> pushConstants = new ArrayList<>();
        /** Members of each uniform buffer emitted as plain uniforms, by set and binding key. */
        final Map<Long, List<Leaf>> plainBlocks = new HashMap<>();
        final SortedSet<Integer> attributes = new TreeSet<>();
        final SortedSet<Integer> fragOutputs = new TreeSet<>();

    }

    static String uniformBlock(int set, int binding) {
        return "jme_S" + set + "_B" + binding;
    }

    static String uniformInstance(int set, int binding) {
        return "jme_s" + set + "_b" + binding;
    }

    static String attribute(int location) {
        return "jme_attr" + location;
    }

    static String fragOutput(int location) {
        return "jme_out" + location;
    }

    /**
     * @param spirv SPIR-V code
     * @param stage stage of the code
     * @param o how to compile
     * @return the GLSL and what it uses
     */
    static Result translate(ByteBuffer spirv, ShaderStage stage, Options o) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer pp = stack.mallocPointer(1);
            check(0L, spvc_context_create(pp), "create context");
            long ctx = pp.get(0);
            try {
                IntBuffer words = MemoryUtil.memIntBuffer(MemoryUtil.memAddress(spirv), spirv.remaining() / 4);
                check(ctx, spvc_context_parse_spirv(ctx, words, words.remaining(), pp), "parse SPIR-V");
                long ir = pp.get(0);
                check(ctx, spvc_context_create_compiler(ctx, SPVC_BACKEND_GLSL, ir, SPVC_CAPTURE_MODE_COPY, pp), "create compiler");
                long comp = pp.get(0);
                check(ctx, spvc_compiler_create_compiler_options(comp, pp), "create options");
                long opts = pp.get(0);
                spvc_compiler_options_set_uint(opts, SPVC_COMPILER_OPTION_GLSL_VERSION, o.glslVersion);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_GLSL_ES, false);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_GLSL_VULKAN_SEMANTICS, false);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_GLSL_ENABLE_420PACK_EXTENSION, false);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_GLSL_SUPPORT_NONZERO_BASE_INSTANCE, false);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_FLIP_VERTEX_Y, o.flipY);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_FIXUP_DEPTH_CONVENTION, o.fixupDepth);
                spvc_compiler_options_set_bool(opts, SPVC_COMPILER_OPTION_GLSL_EMIT_UNIFORM_BUFFER_AS_PLAIN_UNIFORMS, o.plainUniformBuffers);
                check(ctx, spvc_compiler_install_compiler_options(comp, opts), "install options");

                Result r = new Result();
                check(ctx, spvc_compiler_create_shader_resources(comp, pp), "reflect resources");
                long res = pp.get(0);
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_UNIFORM_BUFFER, stack)) {
                    int set = descriptorSet(comp, u.id()), binding = binding(comp, u.id());
                    String block = uniformBlock(set, binding), instance = uniformInstance(set, binding);
                    spvc_compiler_set_name(comp, u.base_type_id(), block);
                    spvc_compiler_set_name(comp, u.id(), instance);
                    int count = arraySize(comp, u.type_id());
                    if (o.plainUniformBuffers) {
                        if (count != 1) {
                            throw new UnsupportedOperationException("Arrays of uniform buffers need OpenGL uniform buffers.");
                        }
                        List<Leaf> leaves = new ArrayList<>();
                        reflectStruct(comp, u.base_type_id(), instance, 0, leaves, stack);
                        r.plainBlocks.put(GlPipelineLayout.key(set, binding), leaves);
                    }
                    r.resources.add(new Resource(ResourceKind.UniformBuffer, set, binding, count, block));
                }
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_STORAGE_BUFFER, stack)) {
                    int set = descriptorSet(comp, u.id()), binding = binding(comp, u.id());
                    String block = "jme_SS" + set + "_B" + binding;
                    spvc_compiler_set_name(comp, u.base_type_id(), block);
                    spvc_compiler_set_name(comp, u.id(), "jme_ss" + set + "_b" + binding);
                    r.resources.add(new Resource(ResourceKind.StorageBuffer, set, binding, arraySize(comp, u.type_id()), block));
                }
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_SAMPLED_IMAGE, stack)) {
                    int set = descriptorSet(comp, u.id()), binding = binding(comp, u.id());
                    String name = "jme_t" + set + "_b" + binding;
                    spvc_compiler_set_name(comp, u.id(), name);
                    r.resources.add(new Resource(ResourceKind.Texture, set, binding, arraySize(comp, u.type_id()), name));
                }
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_STORAGE_IMAGE, stack)) {
                    int set = descriptorSet(comp, u.id()), binding = binding(comp, u.id());
                    String name = "jme_i" + set + "_b" + binding;
                    spvc_compiler_set_name(comp, u.id(), name);
                    r.resources.add(new Resource(ResourceKind.Image, set, binding, arraySize(comp, u.type_id()), name));
                }
                if (!list(ctx, res, SPVC_RESOURCE_TYPE_SEPARATE_IMAGE, stack).isEmpty()
                        || !list(ctx, res, SPVC_RESOURCE_TYPE_SEPARATE_SAMPLERS, stack).isEmpty()) {
                    throw new UnsupportedOperationException("OpenGL engines do not support separate images and samplers.");
                }
                if (!list(ctx, res, SPVC_RESOURCE_TYPE_SUBPASS_INPUT, stack).isEmpty()) {
                    throw new UnsupportedOperationException("OpenGL engines do not support subpass inputs.");
                }
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_PUSH_CONSTANT, stack)) {
                    spvc_compiler_set_name(comp, u.base_type_id(), "jme_PC");
                    spvc_compiler_set_name(comp, u.id(), "jme_pc");
                    reflectStruct(comp, u.base_type_id(), "jme_pc", 0, r.pushConstants, stack);
                }
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_STAGE_INPUT, stack)) {
                    int loc = spvc_compiler_get_decoration(comp, u.id(), SpvDecorationLocation);
                    if (stage == ShaderStage.Vertex) {
                        spvc_compiler_set_name(comp, u.id(), attribute(loc));
                        r.attributes.add(loc);
                    } else {
                        spvc_compiler_set_name(comp, u.id(), "jme_v" + loc);
                    }
                }
                for (SpvcReflectedResource u : list(ctx, res, SPVC_RESOURCE_TYPE_STAGE_OUTPUT, stack)) {
                    int loc = spvc_compiler_get_decoration(comp, u.id(), SpvDecorationLocation);
                    if (stage == ShaderStage.Fragment) {
                        spvc_compiler_set_name(comp, u.id(), fragOutput(loc));
                        r.fragOutputs.add(loc);
                    } else {
                        spvc_compiler_set_name(comp, u.id(), "jme_v" + loc);
                    }
                }

                if (!o.specialization.isEmpty()) {
                    PointerBuffer count = stack.mallocPointer(1);
                    check(ctx, spvc_compiler_get_specialization_constants(comp, pp, count), "reflect specialization constants");
                    if (count.get(0) > 0) {
                        for (SpvcSpecializationConstant c : SpvcSpecializationConstant.create(pp.get(0), (int)count.get(0))) {
                            Integer value = o.specialization.get(c.constant_id());
                            if (value != null) {
                                spvc_constant_set_scalar_u32(spvc_compiler_get_constant_handle(comp, c.id()), 0, 0, value);
                            }
                        }
                    }
                }

                check(ctx, spvc_compiler_compile(comp, pp), "compile GLSL");
                r.glsl = MemoryUtil.memUTF8(pp.get(0));
                return r;
            } finally {
                spvc_context_destroy(ctx);
            }
        }
    }

    /**
     * @return resources of {@code type}, which stay valid until the context is destroyed
     */
    private static List<SpvcReflectedResource> list(long ctx, long res, int type, MemoryStack stack) {
        PointerBuffer list = stack.mallocPointer(1), count = stack.mallocPointer(1);
        check(ctx, spvc_resources_get_resource_list_for_type(res, type, list, count), "list resources");
        int n = (int)count.get(0);
        if (n == 0 || list.get(0) == 0L) {
            return Collections.emptyList();
        }
        List<SpvcReflectedResource> out = new ArrayList<>(n);
        for (SpvcReflectedResource r : SpvcReflectedResource.create(list.get(0), n)) {
            out.add(r);
        }
        return out;
    }

    /**
     * Reads the descriptor set of a resource and removes the decoration, so the GLSL declares no
     * binding of its own.
     */
    private static int descriptorSet(long comp, int id) {
        int set = spvc_compiler_get_decoration(comp, id, SpvDecorationDescriptorSet);
        spvc_compiler_unset_decoration(comp, id, SpvDecorationDescriptorSet);
        return set;
    }

    private static int binding(long comp, int id) {
        int binding = spvc_compiler_get_decoration(comp, id, SpvDecorationBinding);
        spvc_compiler_unset_decoration(comp, id, SpvDecorationBinding);
        return binding;
    }

    /**
     * @return element count of a resource array, or 1 if it is no array
     */
    private static int arraySize(long comp, int typeId) {
        long type = spvc_compiler_get_type_handle(comp, typeId);
        if (spvc_type_get_num_array_dimensions(type) == 0) {
            return 1;
        }
        int size = 1;
        for (int i = 0; i < spvc_type_get_num_array_dimensions(type); i++) {
            size *= Math.max(1, spvc_type_get_array_dimension(type, i));
        }
        return size;
    }

    /**
     * Lists the basic type members of a struct, expanding arrays and nested structs, and names
     * the members {@code m<index>}.
     */
    private static void reflectStruct(long comp, int structTypeId, String prefix, int baseOffset,
                                      List<Leaf> out, MemoryStack stack) {
        long type = spvc_compiler_get_type_handle(comp, structTypeId);
        int self = spvc_type_get_base_type_id(type);
        long struct = spvc_compiler_get_type_handle(comp, self);
        IntBuffer value = stack.mallocInt(1);
        int members = spvc_type_get_num_member_types(struct);
        for (int i = 0; i < members; i++) {
            String name = "m" + i;
            spvc_compiler_set_member_name(comp, self, i, name);
            int memberId = spvc_type_get_member_type(struct, i);
            long member = spvc_compiler_get_type_handle(comp, memberId);
            spvc_compiler_type_struct_member_offset(comp, struct, i, value);
            int offset = baseOffset + value.get(0);
            int matrixStride = 0;
            if (spvc_type_get_columns(member) > 1) {
                spvc_compiler_type_struct_member_matrix_stride(comp, struct, i, value);
                matrixStride = value.get(0);
            }
            int dims = spvc_type_get_num_array_dimensions(member);
            if (dims == 0) {
                reflectValue(comp, memberId, member, prefix + "." + name, offset, matrixStride, out, stack);
            } else if (dims == 1) {
                int length = spvc_type_get_array_dimension(member, 0);
                if (length == 0) {
                    continue; // runtime sized arrays cannot be plain uniforms
                }
                spvc_compiler_type_struct_member_array_stride(comp, struct, i, value);
                int stride = value.get(0);
                for (int e = 0; e < length; e++) {
                    reflectValue(comp, memberId, member, prefix + "." + name + "[" + e + "]",
                            offset + e * stride, matrixStride, out, stack);
                }
            } else {
                throw new UnsupportedOperationException("Multidimensional arrays cannot be plain uniforms in OpenGL engines.");
            }
        }
    }

    private static void reflectValue(long comp, int typeId, long type, String name, int offset, int matrixStride,
                                     List<Leaf> out, MemoryStack stack) {
        int base = spvc_type_get_basetype(type);
        if (base == SPVC_BASETYPE_STRUCT) {
            reflectStruct(comp, typeId, name, offset, out, stack);
            return;
        }
        out.add(new Leaf(name, offset, base, spvc_type_get_vector_size(type), spvc_type_get_columns(type), matrixStride));
    }

    private static void check(long ctx, int result, String what) {
        if (result != SPVC_SUCCESS) {
            String msg = ctx != 0L ? spvc_context_get_last_error_string(ctx) : null;
            throw new IllegalStateException("SPIRV-Cross failed to " + what + (msg != null ? ": " + msg : "."));
        }
    }

}
