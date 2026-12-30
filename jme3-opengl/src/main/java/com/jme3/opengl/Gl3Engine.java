package com.jme3.opengl;

import com.jme3.buffer.BufferType;
import com.jme3.buffer.GpuBuffer;
import com.jme3.image.Sampler;
import com.jme3.util.Flag;

import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL33.*;

/**
 * OpenGL engine for OpenGL 3.3 core contexts and later: uniform buffers, sampler objects and a
 * vertex array object, plus where the context has them texture storage and views (4.2, 4.3),
 * shader storage buffers and images (4.3), direct image copies (4.3) and clip control (4.5),
 * which lets Vulkan's clip space convention be used without changing shaders.
 */
public class Gl3Engine extends GlEngine {

    private static final int[] GLSL_VERSIONS = {460, 450, 440, 430, 420, 410, 400, 330};

    private final int glslVersion;
    private final int vertexArray;
    private final Map<GlSampler.State, Integer> samplerObjects = new HashMap<>();

    /**
     * Creates an OpenGL 3.3 engine.
     *
     * @param caps capabilities of the current context, which must support OpenGL 3.3
     */
    public Gl3Engine(GlCaps caps) {
        super(caps);
        if (!caps.atLeast(330)) {
            throw new UnsupportedOperationException("OpenGL 3.3 is required, but the context has " + caps.versionString + ".");
        }
        int v = 330;
        for (int candidate : GLSL_VERSIONS) {
            if (candidate <= caps.glslVersion) {
                v = candidate;
                break;
            }
        }
        glslVersion = v;
        vertexArray = glGenVertexArrays();
    }

    /**
     * Gets a sampler object with the state of {@code s}, created on first use and kept until the
     * engine is destroyed. Used for samplers without objects of their own, such as those of
     * {@code GlTexture}.
     *
     * @return the sampler object
     */
    int getSamplerObject(Sampler s) {
        return samplerObjects.computeIfAbsent(GlSampler.State.of(s), k -> GlSampler.createObject(this, k));
    }

    /**
     * @return the vertex array object all vertex attributes are set up in
     */
    int getVertexArray() {
        return vertexArray;
    }

    @Override
    protected boolean hasHostShadow(BufferType type, Flag<GpuBuffer.Role> roles) {
        return false;
    }

    @Override
    protected GlCommandBuffer createCommandBuffer(GlCommandPool pool) {
        return new Gl3CommandBuffer(pool);
    }

    @Override
    public int getGlslVersion() {
        return glslVersion;
    }

    @Override
    public boolean isPlainUniformBuffers() {
        return false;
    }

    @Override
    public boolean isSamplerObjects() {
        return true;
    }

    @Override
    public int getScratchBufferTarget() {
        return GL_COPY_WRITE_BUFFER;
    }

    @Override
    public void destroy() {
        checkGlThread();
        for (int id : samplerObjects.values()) {
            glDeleteSamplers(id);
        }
        samplerObjects.clear();
        glBindVertexArray(0);
        glDeleteVertexArrays(vertexArray);
        super.destroy();
    }

}
