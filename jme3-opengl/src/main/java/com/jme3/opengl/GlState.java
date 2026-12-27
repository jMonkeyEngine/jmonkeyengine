package com.jme3.opengl;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL45.*;

/**
 * Last known state of the OpenGL context, so redundant state changes are skipped. Plays the role
 * of {@code RenderContext} in {@code GLRenderer}. Only the engine changes the context; anything
 * else that does must call {@link #invalidate()} afterwards.
 */
public class GlState {

    private static final int UNKNOWN = Integer.MIN_VALUE;

    private final GlCaps caps;
    private final Map<Integer, Boolean> enabled = new HashMap<>();
    private int program, vertexArray, activeUnit, drawFramebuffer, readFramebuffer;
    private int[] textures, textureTargets, samplers;
    private final int[] viewport = new int[4], scissor = new int[4];
    private float depthNear = Float.NaN, depthFar = Float.NaN;
    private int clipOrigin, frontFace, cullFace, polygonMode, depthFunc;
    private Boolean depthMask;
    private int colorMask;
    private int blendSrcRgb, blendDstRgb, blendSrcA, blendDstA, blendEqRgb, blendEqA;
    private float offsetFactor = Float.NaN, offsetUnits = Float.NaN, offsetClamp = Float.NaN;
    private final int[] stencilFront = new int[4], stencilBack = new int[4];
    private int logicOp;
    private final Map<Integer, Object> textureParams = new HashMap<>();

    public GlState(GlCaps caps) {
        this.caps = caps;
        invalidate();
    }

    /**
     * Forgets all known state, so every following change is applied.
     */
    public void invalidate() {
        enabled.clear();
        program = vertexArray = activeUnit = drawFramebuffer = readFramebuffer = UNKNOWN;
        textures = new int[Math.max(caps.maxTextureUnits, 1)];
        textureTargets = new int[textures.length];
        samplers = new int[textures.length];
        Arrays.fill(textures, UNKNOWN);
        Arrays.fill(samplers, UNKNOWN);
        Arrays.fill(viewport, UNKNOWN);
        Arrays.fill(scissor, UNKNOWN);
        depthNear = depthFar = Float.NaN;
        clipOrigin = frontFace = cullFace = polygonMode = depthFunc = colorMask = logicOp = UNKNOWN;
        depthMask = null;
        blendSrcRgb = blendDstRgb = blendSrcA = blendDstA = blendEqRgb = blendEqA = UNKNOWN;
        offsetFactor = offsetUnits = offsetClamp = Float.NaN;
        Arrays.fill(stencilFront, UNKNOWN);
        Arrays.fill(stencilBack, UNKNOWN);
    }

    public void enable(int cap, boolean enable) {
        Boolean last = enabled.put(cap, enable);
        if (last == null || last != enable) {
            if (enable) glEnable(cap);
            else glDisable(cap);
        }
    }

    public void useProgram(int id) {
        if (program != id) {
            glUseProgram(id);
            program = id;
        }
    }

    public int getProgram() {
        return program;
    }

    public void bindVertexArray(int id) {
        if (vertexArray != id) {
            glBindVertexArray(id);
            vertexArray = id;
        }
    }

    public void bindDrawFramebuffer(int id) {
        if (drawFramebuffer != id) {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, id);
            drawFramebuffer = id;
        }
    }

    public void bindReadFramebuffer(int id) {
        if (readFramebuffer != id) {
            glBindFramebuffer(GL_READ_FRAMEBUFFER, id);
            readFramebuffer = id;
        }
    }

    /**
     * Binds both the draw and read framebuffer.
     */
    public void bindFramebuffer(int id) {
        if (drawFramebuffer != id || readFramebuffer != id) {
            glBindFramebuffer(GL_FRAMEBUFFER, id);
            drawFramebuffer = readFramebuffer = id;
        }
    }

    /**
     * Forgets the framebuffer bindings, for after a framebuffer was deleted.
     */
    public void forgetFramebuffers() {
        drawFramebuffer = readFramebuffer = UNKNOWN;
    }

    public void activeTexture(int unit) {
        if (activeUnit != unit) {
            glActiveTexture(GL_TEXTURE0 + unit);
            activeUnit = unit;
        }
    }

    /**
     * Binds a texture to a texture unit.
     */
    public void bindTexture(int unit, int target, int texture) {
        if (textures[unit] != texture || textureTargets[unit] != target) {
            activeTexture(unit);
            glBindTexture(target, texture);
            textures[unit] = texture;
            textureTargets[unit] = target;
        }
    }

    /**
     * Records that the texture of a unit was changed by a call outside this class, such as
     * {@code GlImage.update}, which binds to the active unit.
     */
    public void textureBoundExternally(int unit, int target, int texture) {
        activeUnit = unit;
        textures[unit] = texture;
        textureTargets[unit] = target;
    }

    public void forgetTexture(int texture) {
        for (int i = 0; i < textures.length; i++) {
            if (textures[i] == texture) textures[i] = UNKNOWN;
        }
        textureParams.remove(texture);
        textureParams.remove(-texture - 1);
    }

    /**
     * Records parameters applied to a texture, so they are only applied again if they change.
     * Forgotten when the texture is {@link #forgetTexture forgotten}.
     *
     * @param texture texture name
     * @param params value describing the parameters
     * @return true if they differ from the last recorded and must be applied
     */
    public boolean textureParams(int texture, Object params) {
        return !params.equals(textureParams.put(texture, params));
    }

    public void bindSampler(int unit, int sampler) {
        if (samplers[unit] != sampler) {
            glBindSampler(unit, sampler);
            samplers[unit] = sampler;
        }
    }

    public void forgetSampler(int sampler) {
        for (int i = 0; i < samplers.length; i++) {
            if (samplers[i] == sampler) samplers[i] = UNKNOWN;
        }
    }

    public void viewport(int x, int y, int w, int h) {
        if (viewport[0] != x || viewport[1] != y || viewport[2] != w || viewport[3] != h) {
            glViewport(x, y, w, h);
            viewport[0] = x; viewport[1] = y; viewport[2] = w; viewport[3] = h;
        }
    }

    public void scissor(int x, int y, int w, int h) {
        if (scissor[0] != x || scissor[1] != y || scissor[2] != w || scissor[3] != h) {
            glScissor(x, y, w, h);
            scissor[0] = x; scissor[1] = y; scissor[2] = w; scissor[3] = h;
        }
    }

    public void depthRange(float near, float far) {
        if (depthNear != near || depthFar != far) {
            glDepthRange(near, far);
            depthNear = near;
            depthFar = far;
        }
    }

    /**
     * Sets the clip control origin, with a [0, 1] depth range. Only called if clip control is
     * supported.
     */
    public void clipOrigin(int origin) {
        if (clipOrigin != origin) {
            glClipControl(origin, GL_ZERO_TO_ONE);
            clipOrigin = origin;
        }
    }

    public void frontFace(int mode) {
        if (frontFace != mode) {
            glFrontFace(mode);
            frontFace = mode;
        }
    }

    /**
     * @param face face to cull, or 0 to disable culling
     */
    public void cullFace(int face) {
        enable(GL_CULL_FACE, face != 0);
        if (face != 0 && cullFace != face) {
            glCullFace(face);
            cullFace = face;
        }
    }

    public void polygonMode(int mode) {
        if (polygonMode != mode) {
            glPolygonMode(GL_FRONT_AND_BACK, mode);
            polygonMode = mode;
        }
    }

    public void depthFunc(int func) {
        if (depthFunc != func) {
            glDepthFunc(func);
            depthFunc = func;
        }
    }

    public void depthMask(boolean mask) {
        if (depthMask == null || depthMask != mask) {
            glDepthMask(mask);
            depthMask = mask;
        }
    }

    /**
     * @param mask bits 0 to 3 enable writing red, green, blue and alpha
     */
    public void colorMask(int mask) {
        if (colorMask != mask) {
            glColorMask((mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0);
            colorMask = mask;
        }
    }

    public void blendFunc(int srcRgb, int dstRgb, int srcA, int dstA) {
        if (blendSrcRgb != srcRgb || blendDstRgb != dstRgb || blendSrcA != srcA || blendDstA != dstA) {
            glBlendFuncSeparate(srcRgb, dstRgb, srcA, dstA);
            blendSrcRgb = srcRgb; blendDstRgb = dstRgb; blendSrcA = srcA; blendDstA = dstA;
        }
    }

    public void blendEquation(int rgb, int a) {
        if (blendEqRgb != rgb || blendEqA != a) {
            glBlendEquationSeparate(rgb, a);
            blendEqRgb = rgb;
            blendEqA = a;
        }
    }

    public void polygonOffset(float factor, float units, float clamp) {
        if (offsetFactor != factor || offsetUnits != units || offsetClamp != clamp) {
            if (clamp != 0f && caps.gl.OpenGL46) {
                org.lwjgl.opengl.GL46.glPolygonOffsetClamp(factor, units, clamp);
            } else {
                glPolygonOffset(factor, units);
            }
            offsetFactor = factor;
            offsetUnits = units;
            offsetClamp = clamp;
        }
    }

    public void stencil(int face, int func, int sfail, int dpfail, int dppass) {
        int[] s = face == GL_FRONT ? stencilFront : stencilBack;
        if (s[0] != func) {
            // the public API has no stencil reference or masks, so they are fixed at 0 and ~0
            glStencilFuncSeparate(face, func, 0, 0xFF);
            s[0] = func;
        }
        if (s[1] != sfail || s[2] != dpfail || s[3] != dppass) {
            glStencilOpSeparate(face, sfail, dpfail, dppass);
            s[1] = sfail; s[2] = dpfail; s[3] = dppass;
        }
    }

    public void logicOp(int op) {
        if (logicOp != op) {
            glLogicOp(op);
            logicOp = op;
        }
    }

    public GlCaps getCaps() {
        return caps;
    }

}
