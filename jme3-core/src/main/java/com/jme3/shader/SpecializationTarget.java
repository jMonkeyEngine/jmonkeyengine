package com.jme3.shader;

import com.jme3.pipeline.SpecializationConstants;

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
     * @param value value, as {@link SpecializationConstants#encode(String, Object)
     *              accepted} for the constant's type
     */
    void specialize(Specialization<?> constant, Object value);

}
