package com.jme3.pipeline;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Values given to a pipeline's specialization constants, by constant id. Constants without a value
 * keep the default declared in the shader. Immutable, and compared by value, so it can be part of
 * pipeline identity.
 * <p>
 * Every value is 4 bytes: a {@code bool} is a {@code VkBool32}, and {@code int}, {@code uint} and
 * {@code float} are their 32-bit representations. The same values are given to every stage of a
 * pipeline; Vulkan ignores ids a stage doesn't declare.
 */
public final class SpecializationConstants {

    private static final SpecializationConstants EMPTY = new SpecializationConstants(Collections.emptyMap());

    private final Map<Integer, Integer> values;

    private SpecializationConstants(Map<Integer, Integer> values) {
        this.values = values;
    }

    /**
     * Returns the empty set of constants.
     *
     * @return constants that give no values, so every constant keeps its default
     */
    public static SpecializationConstants empty() {
        return EMPTY;
    }

    /**
     * Returns constants giving the given values.
     *
     * @param values 32-bit value of each constant, by constant id; copied
     * @return constants giving {@code values}
     */
    public static SpecializationConstants of(Map<Integer, Integer> values) {
        return values.isEmpty() ? EMPTY : new SpecializationConstants(Collections.unmodifiableMap(new TreeMap<>(values)));
    }

    /**
     * Converts a Java value to the 32 bits a specialization constant of GLSL type {@code type} is
     * given: a {@link Boolean} for {@code bool}, an {@link Integer} for {@code int} and {@code uint},
     * and a {@link Float} for {@code float}.
     *
     * @param type GLSL type of the constant
     * @param value value to give it
     * @return bits of the value
     * @throws IllegalArgumentException if {@code value} doesn't suit {@code type}, or {@code type}
     *                                  can't be a specialization constant
     */
    public static int encode(String type, Object value) {
        switch (type) {
            case "bool":
                if (value instanceof Boolean) {
                    return (Boolean)value ? 1 : 0;
                }
                break;
            case "int":
            case "uint":
                if (value instanceof Integer) {
                    return (Integer)value;
                }
                break;
            case "float":
                if (value instanceof Float) {
                    return Float.floatToRawIntBits((Float)value);
                }
                break;
            default:
                throw new IllegalArgumentException("Type " + type + " cannot be a specialization constant.");
        }
        throw new IllegalArgumentException("Value " + value + " is not valid for a specialization constant of type " + type + ".");
    }

    /**
     * Returns the values by constant id.
     *
     * @return 32-bit value of each constant given one, by constant id
     */
    public Map<Integer, Integer> getValues() {
        return values;
    }

    /**
     * Tests whether no constant is given a value.
     *
     * @return true if empty
     */
    public boolean isEmpty() {
        return values.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return values.equals(((SpecializationConstants)o).values);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(values);
    }

    @Override
    public String toString() {
        return "SpecializationConstants" + values;
    }

}
