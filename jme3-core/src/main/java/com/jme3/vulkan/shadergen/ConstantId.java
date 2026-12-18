package com.jme3.vulkan.shadergen;

import com.jme3.vulkan.shadergen.vars.Var;

/**
 * Key of a {@link Specialization specialization constant}. Keys are compared by identity: each
 * {@link Global#specialization(Var) new constant} has its own, and a constant
 * {@link Global#specialization(Specialization, Var) overriding} another shares the original's,
 * which is how it hides the original within a shader.
 *
 * <p>The key carries no {@code constant_id}. A shader assigns one to each constant it uses when
 * it is compiled; see {@link Shader#getSpecializationId(Specialization)}.</p>
 */
public final class ConstantId {

    ConstantId() {}

    @Override
    public String toString() {
        return "ConstantId@" + Integer.toHexString(System.identityHashCode(this));
    }

}
