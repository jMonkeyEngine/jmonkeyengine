package com.jme3.opengl;

import com.jme3.descriptors.BufferArtifact;
import com.jme3.image.GpuImage;
import com.jme3.image.Sampler;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.util.Flag;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.system.MemoryUtil;

import java.util.List;
import java.util.logging.Logger;

import static org.lwjgl.opengl.GL31.*;

/**
 * Command buffer of a {@link Gl2Engine}: uniform buffers are uploaded as plain uniforms, sampler
 * state is applied to the parameters of the sampled texture, buffers are copied between their
 * host copies, and attachments are cleared one draw buffer at a time.
 */
public class Gl2CommandBuffer extends GlCommandBuffer {

    private static final Logger LOGGER = Logger.getLogger(Gl2CommandBuffer.class.getName());
    private static boolean warnedRestart = false;

    /**
     * Creates a command buffer.
     *
     * @param pool pool of a {@link Gl2Engine}
     */
    protected Gl2CommandBuffer(GlCommandPool pool) {
        super(pool);
    }

    @Override
    protected void bindDescriptors(GlProgram program) {
        GlPipelineLayout layout = pipeline.getGlLayout();
        for (int s = 0; s < sets.size(); s++) {
            GlDescriptorSet set = sets.get(s);
            if (set == null) continue;
            for (GlPipelineLayout.Slot slot : layout.getSlots(s)) {
                for (int e = 0; e < slot.count; e++) {
                    Object value = set.getValue(slot.binding, e), artifact = set.getArtifact(slot.binding, e);
                    switch (slot.kind) {
                        case UniformBuffer:
                            long key = GlPipelineLayout.key(slot.set, slot.binding);
                            if (e == 0 && artifact instanceof BufferArtifact && program.hasPlainBlock(key)) {
                                BufferArtifact a = (BufferArtifact)artifact;
                                GlBuffer b = engine.findBuffer(a.getHandle());
                                if (b != null) {
                                    b.refreshShadow();
                                    b.sync();
                                    program.uploadPlainBlock(key, b, Math.toIntExact(a.getOffset() + dynamicOffset(slot, e)));
                                }
                            }
                            break;
                        case Texture:
                            bindTexture(slot.unit + e, value, artifact);
                            break;
                        default:
                            throw new UnsupportedOperationException("OpenGL 2 engines do not support " + slot.type + " descriptors.");
                    }
                }
            }
        }
    }

    @Override
    protected void applySampler(int unit, int target, int texture, Sampler sampler) {
        GlSampler.State s = GlSampler.State.of(sampler);
        if (!state.textureParams(texture, s)) {
            return;
        }
        state.activeTexture(unit);
        GlEnums.applySampler(s, new GlEnums.ParamTarget() {
            @Override
            public void parameter(int pname, int value) {
                glTexParameteri(target, pname, value);
            }
            @Override
            public void parameter(int pname, float value) {
                glTexParameterf(target, pname, value);
            }
            @Override
            public void parameter(int pname, float[] value) {
                glTexParameterfv(target, pname, value);
            }
        }, caps, true);
    }

    @Override
    protected void setVertexDivisor(int location, int divisor) {
        if (!caps.instancing) {
            if (divisor != 0) {
                throw new UnsupportedOperationException("The OpenGL context does not support instanced attributes.");
            }
            return;
        }
        if (caps.gl.OpenGL33) {
            org.lwjgl.opengl.GL33.glVertexAttribDivisor(location, divisor);
        } else {
            ARBInstancedArrays.glVertexAttribDivisorARB(location, divisor);
        }
    }

    @Override
    protected void copyBuffer(GlBuffer src, int srcOffset, GlBuffer dst, int dstOffset, int size) {
        src.refreshShadow();
        dst.refreshShadow();
        MemoryUtil.memCopy(MemoryUtil.memAddress0(src.getShadow()) + srcOffset,
                MemoryUtil.memAddress0(dst.getShadow()) + dstOffset, size);
        dst.markHostWritten(dstOffset, size);
        dst.sync();
    }

    @Override
    protected void clearAttachments(List<RenderTarget> colors, RenderTarget depth) {
        for (int i = 0; i < colors.size(); i++) {
            float[] c = clearColor(colors.get(i));
            glDrawBuffer(GL_COLOR_ATTACHMENT0 + i);
            glClearColor(c[0], c[1], c[2], c[3]);
            glClear(GL_COLOR_BUFFER_BIT);
        }
        if (!colors.isEmpty()) {
            int[] buffers = new int[colors.size()];
            for (int i = 0; i < buffers.length; i++) {
                buffers[i] = GL_COLOR_ATTACHMENT0 + i;
            }
            glDrawBuffers(buffers);
        }
        if (depth != null) {
            Flag<GpuImage.Aspect> a = depth.getAspects();
            int bits = 0;
            if (a.contains(GpuImage.Aspect.Depth)) {
                glClearDepth(depth.getClearDepth());
                bits |= GL_DEPTH_BUFFER_BIT;
            }
            if (a.contains(GpuImage.Aspect.Stencil)) {
                glClearStencil(depth.getClearStencil());
                bits |= GL_STENCIL_BUFFER_BIT;
            }
            if (bits != 0) {
                glClear(bits);
            }
        }
    }

    @Override
    protected void applyPrimitiveRestart(boolean enable, int indexType) {
        if (caps.gl.OpenGL31) {
            state.enable(GL_PRIMITIVE_RESTART, enable);
            if (enable) {
                glPrimitiveRestartIndex(indexType == GL_UNSIGNED_BYTE ? 0xFF
                        : indexType == GL_UNSIGNED_SHORT ? 0xFFFF : 0xFFFFFFFF);
            }
        } else if (enable && !warnedRestart) {
            warnedRestart = true;
            LOGGER.log(java.util.logging.Level.WARNING, "The OpenGL context does not support primitive restart; it is ignored.");
        }
    }

    @Override
    protected void bindVertexArray() {
        // OpenGL 2 has no vertex array objects
    }

}
