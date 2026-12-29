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

    /**
     * Creates state for a context, with everything unknown.
     *
     * @param caps capabilities of the context
     */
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

    /**
     * Enables or disables a capability.
     *
     * @param cap capability, such as {@code GL_DEPTH_TEST}
     * @param enable true to enable
     */
    public void enable(int cap, boolean enable) {
        Boolean last = enabled.put(cap, enable);
        if (last == null || last != enable) {
            if (enable) glEnable(cap);
            else glDisable(cap);
        }
    }

    /**
     * Uses a program.
     *
     * @param id program name
     */
    public void useProgram(int id) {
        if (program != id) {
            glUseProgram(id);
            program = id;
        }
    }

    /**
     * Returns the program in use.
     *
     * @return program name
     */
    public int getProgram() {
        return program;
    }

    /**
     * Binds a vertex array object.
     *
     * @param id vertex array name
     */
    public void bindVertexArray(int id) {
        if (vertexArray != id) {
            glBindVertexArray(id);
            vertexArray = id;
        }
    }

    /**
     * Binds the draw framebuffer.
     *
     * @param id framebuffer name
     */
    public void bindDrawFramebuffer(int id) {
        if (drawFramebuffer != id) {
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, id);
            drawFramebuffer = id;
        }
    }

    /**
     * Binds the read framebuffer.
     *
     * @param id framebuffer name
     */
    public void bindReadFramebuffer(int id) {
        if (readFramebuffer != id) {
            glBindFramebuffer(GL_READ_FRAMEBUFFER, id);
            readFramebuffer = id;
        }
    }

    /**
     * Binds both the draw and read framebuffer.
     *
     * @param id framebuffer name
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

    /**
     * Makes a texture unit active.
     *
     * @param unit texture unit index
     */
    public void activeTexture(int unit) {
        if (activeUnit != unit) {
            glActiveTexture(GL_TEXTURE0 + unit);
            activeUnit = unit;
        }
    }

    /**
     * Binds a texture to a texture unit.
     *
     * @param unit texture unit index
     * @param target texture target
     * @param texture texture name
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
     *
     * @param unit texture unit index
     * @param target texture target
     * @param texture texture name
     */
    public void textureBoundExternally(int unit, int target, int texture) {
        activeUnit = unit;
        textures[unit] = texture;
        textureTargets[unit] = target;
    }

    /**
     * Forgets a texture that is being deleted, so its name can be reused.
     *
     * @param texture texture name
     */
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

    /**
     * Binds a sampler object to a texture unit.
     *
     * @param unit texture unit index
     * @param sampler sampler name
     */
    public void bindSampler(int unit, int sampler) {
        if (samplers[unit] != sampler) {
            glBindSampler(unit, sampler);
            samplers[unit] = sampler;
        }
    }

    /**
     * Forgets a sampler that is being deleted.
     *
     * @param sampler sampler name
     */
    public void forgetSampler(int sampler) {
        for (int i = 0; i < samplers.length; i++) {
            if (samplers[i] == sampler) samplers[i] = UNKNOWN;
        }
    }

    /**
     * Sets the viewport.
     *
     * @param x left edge, in pixels
     * @param y bottom edge, in pixels
     * @param w width, in pixels
     * @param h height, in pixels
     */
    public void viewport(int x, int y, int w, int h) {
        if (viewport[0] != x || viewport[1] != y || viewport[2] != w || viewport[3] != h) {
            glViewport(x, y, w, h);
            viewport[0] = x; viewport[1] = y; viewport[2] = w; viewport[3] = h;
        }
    }

    /**
     * Sets the scissor rectangle.
     *
     * @param x left edge, in pixels
     * @param y bottom edge, in pixels
     * @param w width, in pixels
     * @param h height, in pixels
     */
    public void scissor(int x, int y, int w, int h) {
        if (scissor[0] != x || scissor[1] != y || scissor[2] != w || scissor[3] != h) {
            glScissor(x, y, w, h);
            scissor[0] = x; scissor[1] = y; scissor[2] = w; scissor[3] = h;
        }
    }

    /**
     * Sets the depth range.
     *
     * @param near depth of the near plane
     * @param far depth of the far plane
     */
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
     *
     * @param origin {@code GL_LOWER_LEFT} or {@code GL_UPPER_LEFT}
     */
    public void clipOrigin(int origin) {
        if (clipOrigin != origin) {
            glClipControl(origin, GL_ZERO_TO_ONE);
            clipOrigin = origin;
        }
    }

    /**
     * Sets the front face winding.
     *
     * @param mode {@code GL_CW} or {@code GL_CCW}
     */
    public void frontFace(int mode) {
        if (frontFace != mode) {
            glFrontFace(mode);
            frontFace = mode;
        }
    }

    /**
     * Sets the face to cull.
     *
     * @param face face to cull, or 0 to disable culling
     */
    public void cullFace(int face) {
        enable(GL_CULL_FACE, face != 0);
        if (face != 0 && cullFace != face) {
            glCullFace(face);
            cullFace = face;
        }
    }

    /**
     * Sets the polygon mode of both faces.
     *
     * @param mode {@code GL_FILL}, {@code GL_LINE} or {@code GL_POINT}
     */
    public void polygonMode(int mode) {
        if (polygonMode != mode) {
            glPolygonMode(GL_FRONT_AND_BACK, mode);
            polygonMode = mode;
        }
    }

    /**
     * Sets the depth comparison function.
     *
     * @param func comparison function
     */
    public void depthFunc(int func) {
        if (depthFunc != func) {
            glDepthFunc(func);
            depthFunc = func;
        }
    }

    /**
     * Enables or disables depth writes.
     *
     * @param mask true to write depth
     */
    public void depthMask(boolean mask) {
        if (depthMask == null || depthMask != mask) {
            glDepthMask(mask);
            depthMask = mask;
        }
    }

    /**
     * Sets which color channels are written.
     *
     * @param mask bits 0 to 3 enable writing red, green, blue and alpha
     */
    public void colorMask(int mask) {
        if (colorMask != mask) {
            glColorMask((mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0);
            colorMask = mask;
        }
    }

    /**
     * Sets separate RGB and alpha blend factors.
     *
     * @param srcRgb source RGB factor
     * @param dstRgb destination RGB factor
     * @param srcA source alpha factor
     * @param dstA destination alpha factor
     */
    public void blendFunc(int srcRgb, int dstRgb, int srcA, int dstA) {
        if (blendSrcRgb != srcRgb || blendDstRgb != dstRgb || blendSrcA != srcA || blendDstA != dstA) {
            glBlendFuncSeparate(srcRgb, dstRgb, srcA, dstA);
            blendSrcRgb = srcRgb; blendDstRgb = dstRgb; blendSrcA = srcA; blendDstA = dstA;
        }
    }

    /**
     * Sets separate RGB and alpha blend equations.
     *
     * @param rgb RGB equation
     * @param a alpha equation
     */
    public void blendEquation(int rgb, int a) {
        if (blendEqRgb != rgb || blendEqA != a) {
            glBlendEquationSeparate(rgb, a);
            blendEqRgb = rgb;
            blendEqA = a;
        }
    }

    /**
     * Sets the polygon offset. The clamp is applied only on OpenGL 4.6.
     *
     * @param factor slope factor
     * @param units constant offset
     * @param clamp largest offset, or 0 for none
     */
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

    /**
     * Sets the stencil function and operations of a face.
     *
     * @param face {@code GL_FRONT} or {@code GL_BACK}
     * @param func comparison function
     * @param sfail operation when the stencil test fails
     * @param dpfail operation when the depth test fails
     * @param dppass operation when both tests pass
     */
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

    /**
     * Sets the logic operation.
     *
     * @param op logic operation
     */
    public void logicOp(int op) {
        if (logicOp != op) {
            glLogicOp(op);
            logicOp = op;
        }
    }

    /**
     * Returns the capabilities of the context.
     *
     * @return capabilities
     */
    public GlCaps getCaps() {
        return caps;
    }

}
