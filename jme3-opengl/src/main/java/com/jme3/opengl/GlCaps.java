package com.jme3.opengl;

import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL20.GL_MAX_TEXTURE_IMAGE_UNITS;
import static org.lwjgl.opengl.GL20.GL_MAX_VERTEX_ATTRIBS;
import static org.lwjgl.opengl.GL20.GL_SHADING_LANGUAGE_VERSION;
import static org.lwjgl.opengl.GL30.GL_MAX_COLOR_ATTACHMENTS;
import static org.lwjgl.opengl.GL30.GL_MAX_SAMPLES;
import static org.lwjgl.opengl.GL31.GL_MAX_UNIFORM_BUFFER_BINDINGS;
import static org.lwjgl.opengl.GL31.GL_UNIFORM_BUFFER_OFFSET_ALIGNMENT;
import static org.lwjgl.opengl.GL20.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS;
import static org.lwjgl.opengl.GL42.GL_MAX_IMAGE_UNITS;
import static org.lwjgl.opengl.GL43.GL_MAX_SHADER_STORAGE_BUFFER_BINDINGS;
import static org.lwjgl.opengl.GL43.GL_SHADER_STORAGE_BUFFER_OFFSET_ALIGNMENT;

/**
 * Capabilities of the current OpenGL context, ported from {@code GLRenderer.loadCapabilities}
 * without the OpenGL ES parts. Must be created with the context current.
 */
public final class GlCaps {

    private static final Logger LOGGER = Logger.getLogger(GlCaps.class.getName());

    /** LWJGL function table of the context. */
    public final GLCapabilities gl;
    /** Context version, as major * 100 + minor * 10 (for example 330 or 460). */
    public final int version;
    /** Highest GLSL version the context compiles, in the {@code #version} form (for example 330). */
    public final int glslVersion;
    /** Vendor, renderer and version strings reported by the context. */
    public final String vendor, renderer, versionString;
    /** Whether the context is a core profile without compatibility. */
    public final boolean coreProfile;

    /** Whether the context supports framebuffer objects (GL 3.0 or ARB_framebuffer_object). */
    public final boolean framebufferObject;
    /** Whether the context supports framebuffer blits. */
    public final boolean framebufferBlit;
    /** Whether the context supports multisampled renderbuffers. */
    public final boolean framebufferMultisample;
    /** Whether the context supports sRGB framebuffers. */
    public final boolean framebufferSrgb;
    /** Whether the context supports vertex array objects. */
    public final boolean vertexArrayObject;
    /** Whether the context supports instanced drawing and instanced attributes. */
    public final boolean instancing;
    /** Whether the context supports uniform buffer objects. */
    public final boolean uniformBuffers;
    /** Whether the context supports buffer-to-buffer copies. */
    public final boolean copyBuffer;
    /** Whether the context supports sampler objects. */
    public final boolean samplerObjects;
    /** Whether the context supports immutable texture storage. */
    public final boolean textureStorage;
    /** Whether the context supports texture views. */
    public final boolean textureView;
    /** Whether the context supports multisampled textures. */
    public final boolean textureMultisample;
    /** Whether the context supports array textures. */
    public final boolean textureArray;
    /** Whether the context supports cube map array textures. */
    public final boolean textureCubeArray;
    /** Whether the context supports seamless cube map filtering. */
    public final boolean seamlessCubeMap;
    /** Whether the context supports integer texture formats. */
    public final boolean integerTextures;
    /** Whether the context supports floating point texture formats. */
    public final boolean floatTextures;
    /** Whether the context supports half float pixel data. */
    public final boolean halfFloatTextures;
    /** Whether the context supports 32-bit floating point depth. */
    public final boolean depth32F;
    /** Whether the context supports packed depth-stencil formats. */
    public final boolean packedDepthStencil;
    /** Whether the context supports S3TC, RGTC, BPTC and ETC2 compressed formats. */
    public final boolean s3tc, rgtc, bptc, etc2;
    /** Whether the context supports separate vertex attribute formats and bindings. */
    public final boolean vertexAttribBinding;
    /** Whether the context supports shader storage buffers. */
    public final boolean storageBuffers;
    /** Whether the context supports image load and store. */
    public final boolean imageLoadStore;
    /** Whether the context supports clip control. */
    public final boolean clipControl;
    /** Whether the context supports depth clamping. */
    public final boolean depthClamp;
    /** Whether the context supports primitive restart with the fixed maximum index. */
    public final boolean primitiveRestartFixedIndex;
    /** Whether the context supports primitive restart. */
    public final boolean primitiveRestart;
    /** Whether the context supports geometry shaders. */
    public final boolean geometryShaders;
    /** Whether the context supports tessellation shaders. */
    public final boolean tessellationShaders;
    /** Whether the context supports compute shaders. */
    public final boolean computeShaders;
    /** Whether the context supports fence sync objects. */
    public final boolean fenceSync;
    /** Whether the context supports anisotropic filtering. */
    public final boolean anisotropicFiltering;
    /** Whether the context supports multiple draw buffers. */
    public final boolean drawBuffers;
    /** Whether the context supports separate RGB and alpha blend functions. */
    public final boolean blendFuncSeparate;
    /** Whether the context supports separate front and back stencil state. */
    public final boolean separateStencil;
    /** Whether the context supports dual source blending. */
    public final boolean dualSourceBlend;
    /** Whether the context supports independent blend state per draw buffer. */
    public final boolean independentBlend;
    /** Whether the context supports image-to-image copies. */
    public final boolean copyImage;
    /** Whether the context supports multi draw indirect. */
    public final boolean multiDrawIndirect;

    /** Largest texture dimension. */
    public final int maxTextureSize;
    /** Combined texture image units. */
    public final int maxTextureUnits;
    /** Vertex attributes. */
    public final int maxVertexAttribs;
    /** Framebuffer color attachments. */
    public final int maxColorAttachments;
    /** Largest multisample count. */
    public final int maxSamples;
    /** Uniform buffer binding points. */
    public final int maxUniformBufferBindings;
    /** Storage buffer binding points, or 0 if unsupported. */
    public final int maxStorageBufferBindings;
    /** Image units, or 0 if unsupported. */
    public final int maxImageUnits;
    /** Required alignment of uniform buffer binding offsets, in bytes. */
    public final int uniformBufferOffsetAlignment;
    /** Required alignment of storage buffer binding offsets, in bytes. */
    public final int storageBufferOffsetAlignment;
    /** Largest anisotropy, or 1 if unsupported. */
    public final float maxAnisotropy;

    /**
     * Queries the capabilities of the current context, which must be current on this thread.
     */
    public GlCaps() {
        gl = GL.getCapabilities();
        versionString = glGetString(GL_VERSION);
        vendor = glGetString(GL_VENDOR);
        renderer = glGetString(GL_RENDERER);
        version = parseVersion(versionString);
        glslVersion = gl.OpenGL20 ? parseVersion(glGetString(GL_SHADING_LANGUAGE_VERSION)) : 110;
        coreProfile = gl.OpenGL32 && !gl.GL_ARB_compatibility;

        framebufferObject = gl.OpenGL30 || gl.GL_ARB_framebuffer_object;
        framebufferBlit = framebufferObject;
        framebufferMultisample = framebufferObject;
        framebufferSrgb = gl.OpenGL30 || gl.GL_ARB_framebuffer_sRGB || gl.GL_EXT_framebuffer_sRGB;
        vertexArrayObject = gl.OpenGL30 || gl.GL_ARB_vertex_array_object;
        instancing = gl.OpenGL33 || (gl.GL_ARB_draw_instanced && gl.GL_ARB_instanced_arrays);
        uniformBuffers = gl.OpenGL31 || gl.GL_ARB_uniform_buffer_object;
        copyBuffer = gl.OpenGL31 || gl.GL_ARB_copy_buffer;
        samplerObjects = gl.OpenGL33 || gl.GL_ARB_sampler_objects;
        textureStorage = gl.OpenGL42 || gl.GL_ARB_texture_storage;
        textureView = gl.OpenGL43 || gl.GL_ARB_texture_view;
        textureMultisample = gl.OpenGL32 || gl.GL_ARB_texture_multisample;
        textureArray = gl.OpenGL30 || gl.GL_EXT_texture_array;
        textureCubeArray = gl.OpenGL40 || gl.GL_ARB_texture_cube_map_array;
        seamlessCubeMap = gl.OpenGL32 || gl.GL_ARB_seamless_cube_map;
        integerTextures = gl.OpenGL30 || gl.GL_EXT_texture_integer;
        floatTextures = gl.OpenGL30 || gl.GL_ARB_texture_float;
        halfFloatTextures = gl.OpenGL30 || gl.GL_ARB_half_float_pixel;
        depth32F = gl.OpenGL30 || gl.GL_ARB_depth_buffer_float;
        packedDepthStencil = gl.OpenGL30 || gl.GL_EXT_packed_depth_stencil || gl.GL_ARB_framebuffer_object;
        s3tc = gl.GL_EXT_texture_compression_s3tc;
        rgtc = gl.OpenGL30 || gl.GL_ARB_texture_compression_rgtc;
        bptc = gl.OpenGL42 || gl.GL_ARB_texture_compression_bptc;
        etc2 = gl.OpenGL43 || gl.GL_ARB_ES3_compatibility;
        vertexAttribBinding = gl.OpenGL43 || gl.GL_ARB_vertex_attrib_binding;
        storageBuffers = gl.OpenGL43 || gl.GL_ARB_shader_storage_buffer_object;
        imageLoadStore = gl.OpenGL42 || gl.GL_ARB_shader_image_load_store;
        clipControl = gl.OpenGL45 || gl.GL_ARB_clip_control;
        depthClamp = gl.OpenGL32 || gl.GL_ARB_depth_clamp;
        primitiveRestartFixedIndex = gl.OpenGL43 || gl.GL_ARB_ES3_compatibility;
        primitiveRestart = gl.OpenGL31 || primitiveRestartFixedIndex;
        geometryShaders = gl.OpenGL32;
        tessellationShaders = gl.OpenGL40 || gl.GL_ARB_tessellation_shader;
        computeShaders = gl.OpenGL43 || gl.GL_ARB_compute_shader;
        fenceSync = gl.OpenGL32 || gl.GL_ARB_sync;
        anisotropicFiltering = gl.OpenGL46 || gl.GL_EXT_texture_filter_anisotropic || gl.GL_ARB_texture_filter_anisotropic;
        drawBuffers = gl.OpenGL20 || gl.GL_ARB_draw_buffers;
        blendFuncSeparate = gl.OpenGL14 || gl.GL_EXT_blend_func_separate;
        separateStencil = gl.OpenGL20;
        dualSourceBlend = gl.OpenGL33 || gl.GL_ARB_blend_func_extended;
        independentBlend = gl.OpenGL40 || gl.GL_ARB_draw_buffers_blend;
        copyImage = gl.OpenGL43 || gl.GL_ARB_copy_image;
        multiDrawIndirect = gl.OpenGL43 || gl.GL_ARB_multi_draw_indirect;

        maxTextureSize = glGetInteger(GL_MAX_TEXTURE_SIZE);
        maxTextureUnits = gl.OpenGL20 ? Math.min(glGetInteger(GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS),
                Math.max(glGetInteger(GL_MAX_TEXTURE_IMAGE_UNITS), 1) * 6) : 8;
        maxVertexAttribs = gl.OpenGL20 ? glGetInteger(GL_MAX_VERTEX_ATTRIBS) : 16;
        maxColorAttachments = framebufferObject ? glGetInteger(GL_MAX_COLOR_ATTACHMENTS) : 1;
        maxSamples = framebufferMultisample ? glGetInteger(GL_MAX_SAMPLES) : 1;
        maxUniformBufferBindings = uniformBuffers ? glGetInteger(GL_MAX_UNIFORM_BUFFER_BINDINGS) : 0;
        maxStorageBufferBindings = storageBuffers ? glGetInteger(GL_MAX_SHADER_STORAGE_BUFFER_BINDINGS) : 0;
        maxImageUnits = imageLoadStore ? glGetInteger(GL_MAX_IMAGE_UNITS) : 0;
        uniformBufferOffsetAlignment = uniformBuffers ? glGetInteger(GL_UNIFORM_BUFFER_OFFSET_ALIGNMENT) : 16;
        storageBufferOffsetAlignment = storageBuffers ? glGetInteger(GL_SHADER_STORAGE_BUFFER_OFFSET_ALIGNMENT) : 16;
        maxAnisotropy = anisotropicFiltering
                ? glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT) : 1f;

        LOGGER.log(Level.INFO, "OpenGL {0} ({1}), GLSL {2}, {3} / {4}",
                new Object[] {versionString, coreProfile ? "core" : "compatibility", glslVersion, vendor, renderer});
    }

    /**
     * Tests the context version.
     *
     * @param min version, as major * 100 + minor * 10
     * @return true if the context is at least {@code min}
     */
    public boolean atLeast(int min) {
        return version >= min;
    }

    /**
     * Parses a version string such as {@code "4.6.0 NVIDIA 550.1"} or {@code "4.60"}.
     */
    static int parseVersion(String s) {
        if (s == null) {
            return 0;
        }
        int i = 0;
        while (i < s.length() && !Character.isDigit(s.charAt(i))) i++;
        int major = 0, minor = 0, digits = 0;
        for (; i < s.length() && Character.isDigit(s.charAt(i)); i++) {
            major = major * 10 + (s.charAt(i) - '0');
        }
        if (i < s.length() && s.charAt(i) == '.') {
            i++;
            int scale = 100;
            for (; i < s.length() && Character.isDigit(s.charAt(i)) && digits < 2; i++, digits++) {
                minor += (s.charAt(i) - '0') * scale / 10;
                scale /= 10;
            }
        }
        // minor is now in tens (4.6 -> 60, 4.60 -> 60, 3.3 -> 30)
        return major * 100 + minor;
    }

}
