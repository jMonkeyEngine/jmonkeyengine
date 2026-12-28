package com.jme3.opengl;

import com.jme3.descriptors.BufferArtifact;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.image.Sampler;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.util.Flag;

import java.util.List;

import static org.lwjgl.opengl.GL45.*;

/**
 * Command buffer of a {@link Gl3Engine}: descriptors bind to uniform buffer bindings, texture
 * units with sampler objects, shader storage buffer bindings and image units; buffers copy on
 * the device; attachments clear with {@code glClearBuffer}.
 */
public class Gl3CommandBuffer extends GlCommandBuffer {

    private final Gl3Engine engine3;

    /**
     * Creates a command buffer.
     *
     * @param pool pool of a {@link Gl3Engine}
     */
    protected Gl3CommandBuffer(GlCommandPool pool) {
        super(pool);
        this.engine3 = (Gl3Engine)pool.getEngine();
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
                    int unit = slot.unit + e;
                    switch (slot.kind) {
                        case UniformBuffer:
                            if (artifact instanceof BufferArtifact) {
                                BufferArtifact a = (BufferArtifact)artifact;
                                GlBuffer b = engine.findBuffer(a.getHandle());
                                if (b != null) {
                                    b.sync();
                                    glBindBufferRange(GL_UNIFORM_BUFFER, unit, b.getName(), a.getOffset() + dynamicOffset(slot, e), a.getRange());
                                }
                            }
                            break;
                        case StorageBuffer: bindStorageBuffer(unit, artifact, dynamicOffset(slot, e)); break;
                        case Texture: bindTexture(unit, value, artifact); break;
                        case Image: bindImage(unit, value, artifact); break;
                    }
                }
            }
        }
    }

    @Override
    protected void applySampler(int unit, int target, int texture, Sampler sampler) {
        if (target == GL_TEXTURE_2D_MULTISAMPLE || target == GL_TEXTURE_2D_MULTISAMPLE_ARRAY) {
            state.bindSampler(unit, 0); // multisampled textures cannot be filtered
            return;
        }
        int object = sampler instanceof GlSampler ? ((GlSampler)sampler).getObject() : 0;
        state.bindSampler(unit, object != 0 ? object : engine3.getSamplerObject(sampler));
    }

    @Override
    protected void setVertexDivisor(int location, int divisor) {
        glVertexAttribDivisor(location, divisor);
    }

    @Override
    protected void copyBuffer(GlBuffer src, int srcOffset, GlBuffer dst, int dstOffset, int size) {
        glBindBuffer(GL_COPY_READ_BUFFER, src.getName());
        glBindBuffer(GL_COPY_WRITE_BUFFER, dst.getName());
        glCopyBufferSubData(GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, srcOffset, dstOffset, size);
        glBindBuffer(GL_COPY_READ_BUFFER, 0);
        glBindBuffer(GL_COPY_WRITE_BUFFER, 0);
        dst.markDeviceWritten();
    }

    @Override
    protected void clearAttachments(List<RenderTarget> colors, RenderTarget depth) {
        for (int i = 0; i < colors.size(); i++) {
            RenderTarget t = colors.get(i);
            float[] c = clearColor(t);
            Format.Space space = t.getView().getFormat().getSpace();
            if (space == Format.Space.SInt) {
                glClearBufferiv(GL_COLOR, i, new int[] {(int)c[0], (int)c[1], (int)c[2], (int)c[3]});
            } else if (space == Format.Space.UInt) {
                glClearBufferuiv(GL_COLOR, i, new int[] {(int)c[0], (int)c[1], (int)c[2], (int)c[3]});
            } else {
                glClearBufferfv(GL_COLOR, i, c);
            }
        }
        if (depth != null) {
            Flag<GpuImage.Aspect> a = depth.getAspects();
            boolean d = a.contains(GpuImage.Aspect.Depth), s = a.contains(GpuImage.Aspect.Stencil);
            if (d && s) {
                glClearBufferfi(GL_DEPTH_STENCIL, 0, depth.getClearDepth(), depth.getClearStencil());
            } else if (d) {
                glClearBufferfv(GL_DEPTH, 0, new float[] {depth.getClearDepth()});
            } else if (s) {
                glClearBufferiv(GL_STENCIL, 0, new int[] {depth.getClearStencil()});
            }
        }
    }

    @Override
    protected void applyPrimitiveRestart(boolean enable, int indexType) {
        if (caps.primitiveRestartFixedIndex) {
            state.enable(GL_PRIMITIVE_RESTART_FIXED_INDEX, enable);
        } else {
            state.enable(GL_PRIMITIVE_RESTART, enable);
            if (enable) {
                glPrimitiveRestartIndex(indexType == GL_UNSIGNED_BYTE ? 0xFF
                        : indexType == GL_UNSIGNED_SHORT ? 0xFFFF : 0xFFFFFFFF);
            }
        }
    }

    @Override
    protected void bindVertexArray() {
        state.bindVertexArray(engine3.getVertexArray());
    }

}
