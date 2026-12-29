package com.jme3.opengl;

import com.jme3.buffer.BufferType;
import com.jme3.buffer.GpuBuffer;
import com.jme3.util.Flag;

import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;

/**
 * OpenGL engine for OpenGL 2 contexts (2.1 with framebuffer objects), the fallback for hardware
 * without OpenGL 3.3. Uniform buffers become plain uniforms uploaded for each draw from the
 * buffers' host copies, sampler state is applied to texture parameters, buffers are copied on the
 * host, and there are no vertex array objects. Shader storage buffers and images, texture views
 * and clip control are not available.
 */
public class Gl2Engine extends GlEngine {

    private final int glslVersion;

    /**
     * Creates an OpenGL 2.1 engine.
     *
     * @param caps capabilities of the current context, which must support framebuffer objects
     */
    public Gl2Engine(GlCaps caps) {
        super(caps);
        if (!caps.gl.OpenGL21 || !caps.framebufferObject) {
            throw new UnsupportedOperationException("OpenGL 2.1 with framebuffer objects is required, but the context has "
                    + caps.versionString + ".");
        }
        int v = caps.glslVersion;
        glslVersion = v >= 150 ? 150 : v >= 140 ? 140 : v >= 130 ? 130 : 120;
    }

    @Override
    protected boolean hasHostShadow(BufferType type, Flag<GpuBuffer.Role> roles) {
        // plain uniforms are uploaded from the host copy, and buffers are copied on the host
        return true;
    }

    @Override
    protected GlCommandBuffer createCommandBuffer(GlCommandPool pool) {
        return new Gl2CommandBuffer(pool);
    }

    @Override
    public int getGlslVersion() {
        return glslVersion;
    }

    @Override
    public boolean isPlainUniformBuffers() {
        return true;
    }

    @Override
    public boolean isSamplerObjects() {
        return false;
    }

    @Override
    public int getScratchBufferTarget() {
        return GL_ARRAY_BUFFER;
    }

}
