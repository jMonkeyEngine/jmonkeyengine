package com.jme3.opengl;

import com.jme3.vulkan.material.shader.ShaderStage;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.opengl.GL45.*;
import static org.lwjgl.util.spvc.Spvc.*;

/**
 * Linked OpenGL program of a {@link GlPipeline} variant, with its resources assigned to the
 * binding points of the pipeline layout.
 */
final class GlProgram {

    private static final Logger LOGGER = Logger.getLogger(GlProgram.class.getName());

    /**
     * Plain uniform and its location.
     */
    private static final class Uniform {

        final GlslCross.Leaf leaf;
        final int location;

        Uniform(GlslCross.Leaf leaf, int location) {
            this.leaf = leaf;
            this.location = location;
        }

    }

    final int id;
    private final GlEngine engine;
    private final List<Uniform> pushConstants = new ArrayList<>();
    private final Map<Long, List<Uniform>> plainBlocks = new HashMap<>();
    private final Map<Long, long[]> plainBlockUploads = new HashMap<>();
    private Object pushConstantSource;
    private long pushConstantVersion = -1;

    private GlProgram(GlEngine engine, int id) {
        this.engine = engine;
        this.id = id;
    }

    /**
     * Compiles and links the stages.
     *
     * @param engine engine, on its thread
     * @param layout layout assigning binding points
     * @param stages cross compiled stages
     * @return the program
     */
    static GlProgram link(GlEngine engine, GlPipelineLayout layout, Map<ShaderStage, GlslCross.Result> stages) {
        int program = glCreateProgram();
        List<Integer> shaders = new ArrayList<>();
        try {
            for (Map.Entry<ShaderStage, GlslCross.Result> e : stages.entrySet()) {
                int shader = glCreateShader(shaderType(e.getKey()));
                shaders.add(shader);
                glShaderSource(shader, e.getValue().glsl);
                glCompileShader(shader);
                if (glGetShaderi(shader, GL_COMPILE_STATUS) != GL_TRUE) {
                    String log = glGetShaderInfoLog(shader);
                    LOGGER.log(Level.SEVERE, "Bad compile of {0} shader:\n{1}", new Object[] {e.getKey(), numberLines(e.getValue().glsl)});
                    throw new IllegalStateException("Failed to compile cross compiled " + e.getKey() + " shader:\n" + log);
                }
                glAttachShader(program, shader);
            }
            GlslCross.Result vertex = stages.get(ShaderStage.Vertex);
            if (vertex != null) {
                for (int loc : vertex.attributes) {
                    glBindAttribLocation(program, loc, GlslCross.attribute(loc));
                }
            }
            GlslCross.Result fragment = stages.get(ShaderStage.Fragment);
            if (fragment != null && engine.getCaps().gl.OpenGL30) {
                for (int loc : fragment.fragOutputs) {
                    glBindFragDataLocation(program, loc, GlslCross.fragOutput(loc));
                }
            }
            glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) != GL_TRUE) {
                throw new IllegalStateException("Failed to link cross compiled program:\n" + glGetProgramInfoLog(program));
            }
        } catch (RuntimeException e) {
            glDeleteProgram(program);
            throw e;
        } finally {
            for (int s : shaders) {
                glDeleteShader(s);
            }
        }
        GlProgram p = new GlProgram(engine, program);
        p.assignBindings(layout, stages.values());
        engine.checkError("linking program");
        return p;
    }

    private void assignBindings(GlPipelineLayout layout, Collection<GlslCross.Result> stages) {
        engine.getState().useProgram(id);
        Set<String> done = new HashSet<>();
        Map<String, GlslCross.Leaf> pcLeaves = new LinkedHashMap<>();
        for (GlslCross.Result r : stages) {
            for (GlslCross.Resource res : r.resources) {
                if (!done.add(res.kind + ":" + res.set + ":" + res.binding)) {
                    continue;
                }
                GlPipelineLayout.Slot slot = layout.getSlot(res.set, res.binding);
                if (slot == null) {
                    throw new IllegalStateException("Shader uses descriptor set " + res.set + " binding " + res.binding
                            + ", which the pipeline layout lacks.");
                }
                bind(res, slot);
            }
            for (GlslCross.Leaf l : r.pushConstants) {
                pcLeaves.putIfAbsent(l.name, l);
            }
            for (Map.Entry<Long, List<GlslCross.Leaf>> e : r.plainBlocks.entrySet()) {
                if (!plainBlocks.containsKey(e.getKey())) {
                    plainBlocks.put(e.getKey(), locate(e.getValue()));
                }
            }
        }
        pushConstants.addAll(locate(pcLeaves.values()));
    }

    private void bind(GlslCross.Resource res, GlPipelineLayout.Slot slot) {
        int count = Math.min(res.arraySize, slot.count);
        switch (res.kind) {
            case UniformBuffer:
                if (engine.isPlainUniformBuffers()) {
                    return;
                }
                for (int e = 0; e < count; e++) {
                    int index = glGetUniformBlockIndex(id, res.arraySize > 1 ? res.glName + "[" + e + "]" : res.glName);
                    if (index != GL_INVALID_INDEX) {
                        glUniformBlockBinding(id, index, slot.unit + e);
                    }
                }
                break;
            case StorageBuffer:
                for (int e = 0; e < count; e++) {
                    int index = glGetProgramResourceIndex(id, GL_SHADER_STORAGE_BLOCK,
                            res.arraySize > 1 ? res.glName + "[" + e + "]" : res.glName);
                    if (index != GL_INVALID_INDEX) {
                        glShaderStorageBlockBinding(id, index, slot.unit + e);
                    }
                }
                break;
            case Texture:
            case Image:
                int loc = glGetUniformLocation(id, res.glName);
                if (loc < 0 && res.arraySize > 1) {
                    loc = glGetUniformLocation(id, res.glName + "[0]");
                }
                if (loc >= 0) {
                    int[] units = new int[count];
                    for (int e = 0; e < count; e++) {
                        units[e] = slot.unit + e;
                    }
                    glUniform1iv(loc, units);
                }
                break;
        }
    }

    private List<Uniform> locate(Collection<GlslCross.Leaf> leaves) {
        List<Uniform> out = new ArrayList<>();
        for (GlslCross.Leaf l : leaves) {
            int loc = glGetUniformLocation(id, l.name);
            if (loc >= 0) {
                out.add(new Uniform(l, loc));
            }
        }
        return out;
    }

    /**
     * Uploads push constants, unless the program last uploaded the same version of them.
     *
     * @param data push constant data, a direct buffer
     * @param source object the data belongs to
     * @param version version of the data
     */
    void uploadPushConstants(ByteBuffer data, Object source, long version) {
        if (pushConstants.isEmpty() || (source == pushConstantSource && version == pushConstantVersion)) {
            return;
        }
        long address = MemoryUtil.memAddress0(data);
        for (Uniform u : pushConstants) {
            upload(u, address, data.capacity());
        }
        pushConstantSource = source;
        pushConstantVersion = version;
    }

    /**
     * @return true if the uniform buffer of the set and binding key is emitted as plain uniforms
     */
    boolean hasPlainBlock(long key) {
        return plainBlocks.containsKey(key);
    }

    /**
     * Uploads a uniform buffer emitted as plain uniforms, unless the program last uploaded the
     * same version of the same range.
     *
     * @param key set and binding key of the buffer
     * @param buffer buffer holding the values in its host copy
     * @param offset offset of the values in the buffer
     */
    void uploadPlainBlock(long key, GlBuffer buffer, int offset) {
        List<Uniform> uniforms = plainBlocks.get(key);
        ByteBuffer shadow = buffer.getShadow();
        if (uniforms == null || uniforms.isEmpty() || shadow == null) {
            return;
        }
        long[] last = plainBlockUploads.computeIfAbsent(key, k -> new long[] {-1, -1, -1});
        if (last[0] == buffer.getName() && last[1] == offset && last[2] == buffer.getVersion()) {
            return;
        }
        long address = MemoryUtil.memAddress0(shadow) + offset;
        int limit = shadow.capacity() - offset;
        for (Uniform u : uniforms) {
            upload(u, address, limit);
        }
        last[0] = buffer.getName();
        last[1] = offset;
        last[2] = buffer.getVersion();
    }

    private void upload(Uniform u, long address, int limit) {
        GlslCross.Leaf l = u.leaf;
        int cols = Math.max(1, l.columns), rows = Math.max(1, l.vecSize);
        int bytes = l.matrixStride > 0 ? (cols - 1) * l.matrixStride + rows * 4 : rows * 4;
        if (l.offset + bytes > limit) {
            return; // beyond the data given, such as push constants not pushed
        }
        long a = address + l.offset;
        int loc = u.location;
        switch (l.baseType) {
            case SPVC_BASETYPE_FP32:
                if (cols == 1) {
                    switch (rows) {
                        case 1: glUniform1f(loc, MemoryUtil.memGetFloat(a)); break;
                        case 2: glUniform2f(loc, MemoryUtil.memGetFloat(a), MemoryUtil.memGetFloat(a + 4)); break;
                        case 3: glUniform3f(loc, MemoryUtil.memGetFloat(a), MemoryUtil.memGetFloat(a + 4),
                                MemoryUtil.memGetFloat(a + 8)); break;
                        default: glUniform4f(loc, MemoryUtil.memGetFloat(a), MemoryUtil.memGetFloat(a + 4),
                                MemoryUtil.memGetFloat(a + 8), MemoryUtil.memGetFloat(a + 12)); break;
                    }
                } else {
                    float[] m = new float[cols * rows];
                    for (int c = 0; c < cols; c++) {
                        for (int r = 0; r < rows; r++) {
                            m[c * rows + r] = MemoryUtil.memGetFloat(a + (long)c * l.matrixStride + r * 4L);
                        }
                    }
                    uploadMatrix(loc, cols, rows, m);
                }
                break;
            case SPVC_BASETYPE_INT32:
            case SPVC_BASETYPE_BOOLEAN:
                uploadInts(loc, rows, a, false);
                break;
            case SPVC_BASETYPE_UINT32:
                uploadInts(loc, rows, a, engine.getCaps().gl.OpenGL30);
                break;
            case SPVC_BASETYPE_FP64:
                if (cols == 1 && engine.getCaps().gl.OpenGL40) {
                    double[] v = new double[rows];
                    for (int r = 0; r < rows; r++) {
                        v[r] = MemoryUtil.memGetDouble(a + r * 8L);
                    }
                    switch (rows) {
                        case 1: glUniform1dv(loc, v); break;
                        case 2: glUniform2dv(loc, v); break;
                        case 3: glUniform3dv(loc, v); break;
                        default: glUniform4dv(loc, v); break;
                    }
                }
                break;
            default:
                break;
        }
    }

    private static void uploadInts(int loc, int n, long a, boolean unsigned) {
        int[] v = new int[n];
        for (int i = 0; i < n; i++) {
            v[i] = MemoryUtil.memGetInt(a + i * 4L);
        }
        if (unsigned) {
            switch (n) {
                case 1: glUniform1uiv(loc, v); break;
                case 2: glUniform2uiv(loc, v); break;
                case 3: glUniform3uiv(loc, v); break;
                default: glUniform4uiv(loc, v); break;
            }
        } else {
            switch (n) {
                case 1: glUniform1iv(loc, v); break;
                case 2: glUniform2iv(loc, v); break;
                case 3: glUniform3iv(loc, v); break;
                default: glUniform4iv(loc, v); break;
            }
        }
    }

    private static void uploadMatrix(int loc, int cols, int rows, float[] m) {
        switch (cols * 10 + rows) {
            case 22: glUniformMatrix2fv(loc, false, m); break;
            case 33: glUniformMatrix3fv(loc, false, m); break;
            case 44: glUniformMatrix4fv(loc, false, m); break;
            case 23: glUniformMatrix2x3fv(loc, false, m); break;
            case 32: glUniformMatrix3x2fv(loc, false, m); break;
            case 24: glUniformMatrix2x4fv(loc, false, m); break;
            case 42: glUniformMatrix4x2fv(loc, false, m); break;
            case 34: glUniformMatrix3x4fv(loc, false, m); break;
            case 43: glUniformMatrix4x3fv(loc, false, m); break;
            default: break;
        }
    }

    void delete() {
        glDeleteProgram(id);
    }

    static int shaderType(ShaderStage stage) {
        switch (stage) {
            case Vertex: return GL_VERTEX_SHADER;
            case Fragment: return GL_FRAGMENT_SHADER;
            case Geometry: return GL_GEOMETRY_SHADER;
            case TessellationControl: return GL_TESS_CONTROL_SHADER;
            case TessellationEval: return GL_TESS_EVALUATION_SHADER;
            case Compute: return GL_COMPUTE_SHADER;
            default: throw new UnsupportedOperationException("OpenGL has no " + stage + " shaders.");
        }
    }

    private static String numberLines(String source) {
        StringBuilder b = new StringBuilder();
        String[] lines = source.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            b.append(String.format("%4d  ", i + 1)).append(lines[i]).append('\n');
        }
        return b.toString();
    }

}
