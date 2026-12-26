package com.jme3.vulkan.shadergen;

/**
 * Something that takes values for a shader's {@link Specialization specialization constants}, such
 * as a technique's render key, so code that decides the values, e.g. a render pass of an effect,
 * need not know where they are kept.
 */
public interface SpecializationTarget {

    /**
     * Gives {@code constant} the value {@code value}.
     *
     * @param constant specialization constant
     * @param value value, as {@link com.jme3.vulkan.pipeline.SpecializationConstants#encode(String, Object)
     *              accepted} for the constant's type
     */
    void specialize(Specialization<?> constant, Object value);

}
