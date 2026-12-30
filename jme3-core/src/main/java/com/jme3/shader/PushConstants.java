package com.jme3.shader;

import com.jme3.util.struct.ShadeableStruct;
import com.jme3.commands.CommandBuffer;
import com.jme3.shader.struct.ShaderStructs;

import java.nio.ByteBuffer;

/**
 * A shader's push constants: a small block of values recorded directly into the command buffer
 * instead of being read through a descriptor, suited to values that change every draw, such as
 * per-node transforms. It occupies no descriptor binding. A shader has at most one, keyed by
 * {@code PushConstants.class}, which it declares by returning it from
 * {@link Shader#getPushConstants()} rather than holding it in a field.
 * <p>
 * Vulkan declares it as a {@code push_constant} block in the layout of its struct, which may be
 * std140 or std430. Vulkan only guarantees 128 bytes of push constants, so larger blocks need the
 * device's {@code maxPushConstantsSize} to allow them.
 * <p>
 * OpenGL has no push constants, so there it is declared as a std140 uniform block at
 * {@link #getGlBinding() its GL binding}, which must not be used by any other uniform block, and
 * the values are uploaded to a uniform buffer bound there. OpenGL uniform blocks cannot be std430,
 * so a shader compiled for OpenGL needs push constants laid out as std140.
 *
 * @param <T> struct of the push constant values
 */
public class PushConstants <T extends ShadeableStruct> extends BlockGlobal<Class<PushConstants>, T> {

    /**
     * OpenGL uniform buffer binding used when none is given.
     */
    public static final int DEFAULT_GL_BINDING = 0;

    private final int glBinding;

    /**
     * Creates push constants declared on OpenGL at {@link #DEFAULT_GL_BINDING}.
     *
     * @param value struct describing the push constant contents
     */
    public PushConstants(T value) {
        this(DEFAULT_GL_BINDING, value);
    }

    /**
     * Creates push constants declared on OpenGL at a chosen uniform block binding.
     *
     * @param glBinding uniform buffer binding to declare the block at on OpenGL
     * @param value struct of the push constant values
     */
    public PushConstants(int glBinding, T value) {
        super(PushConstants.class, value);
        if (glBinding < 0) {
            throw new IllegalArgumentException("GL binding must be at least 0: " + glBinding);
        }
        this.glBinding = glBinding;
    }

    @Override
    protected T createReference(T value, String name) {
        return ShaderStructs.reference(value, name);
    }

    @Override
    protected void compile(ShaderLogic logic, T value, T ref) {
        String layout = ShaderStructs.getBlockLayout(value);
        String block = logic.generateUniqueName();
        switch (logic.getTarget()) {
            case Vulkan:
                logic.add("layout(push_constant,%s) uniform %s_t{", layout, block);
                break;
            case OpenGL:
                if (!"std140".equals(layout)) {
                    throw new IllegalStateException("Push constants are a uniform block on OpenGL, so they must be laid out as std140, not "
                            + layout + ".");
                }
                logic.add("layout(std140,binding=%d) uniform %s_t{", glBinding, block);
                break;
            default:
                throw new UnsupportedOperationException("Push constants are not supported for " + logic.getTarget() + ".");
        }
        ShaderStructs.declareMembers(logic, value);
        logic.add("}%s;", ShaderStructs.expression(ref));
    }

    /**
     * Records an update of the push constant values.
     *
     * @param cmd command buffer to record to
     * @param buffer new values, from offset 0
     */
    public void set(CommandBuffer cmd, ByteBuffer buffer) {
        cmd.cmdPushConstants(getStages(), 0, buffer);
    }

    /**
     * Returns the size of the push constants.
     *
     * @return size of the push constant values in bytes
     */
    public int getSize() {
        return getValue().size();
    }

    /**
     * Returns the OpenGL uniform block binding.
     *
     * @return uniform buffer binding the block is declared at on OpenGL
     */
    public int getGlBinding() {
        return glBinding;
    }

}
