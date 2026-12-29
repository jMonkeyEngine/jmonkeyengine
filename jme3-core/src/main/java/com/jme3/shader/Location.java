package com.jme3.shader;

import java.util.Objects;

/**
 * Location of a shader resource: a descriptor set and binding, or, through negative set numbers, a
 * specialization constant, macro or the push constants.
 */
public class Location {

    /** Set number of specialization constant locations. */
    public static final int CONSTANTS_SET = -1;
    /** Set number of macro locations. */
    public static final int MACROS_SET = -2;
    /** Set number of the push constants location. */
    public static final int PUSH_CONSTANTS_SET = -3;

    /**
     * Gets the location of a specialization constant.
     *
     * @param id constant id
     * @return location
     */
    public static Location constant(int id) {
        return new Location(CONSTANTS_SET, id);
    }

    /**
     * Gets the location of a macro.
     *
     * @param id macro id
     * @return location
     */
    public static Location macro(int id) {
        return new Location(MACROS_SET, id);
    }

    /**
     * Gets the location of a shader's push constants. A shader has only one push constant block,
     * so there is only one such location.
     *
     * @return push constant location
     */
    public static Location pushConstants() {
        return new Location(PUSH_CONSTANTS_SET, 0);
    }

    private final int set, binding;

    /**
     * Creates a location in descriptor set 0.
     *
     * @param binding binding within the set
     */
    public Location(int binding) {
        this(0, binding);
    }

    /**
     * Creates a location.
     *
     * @param set descriptor set number, or one of the negative set constants
     * @param binding binding within the set
     */
    public Location(int set, int binding) {
        this.set = set;
        this.binding = binding;
    }

    /**
     * Returns the set.
     *
     * @return set
     */
    public int getSet() {
        return set;
    }

    /**
     * Returns the binding.
     *
     * @return binding
     */
    public int getBinding() {
        return binding;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Location location1 = (Location) o;
        return set == location1.set && binding == location1.binding;
    }

    @Override
    public int hashCode() {
        return Objects.hash(set, binding);
    }

    @Override
    public String toString() {
        return "Location{" +
                "set=" + set +
                ", binding=" + binding +
                '}';
    }

    /**
     * Tests whether this is a descriptor location.
     *
     * @return true if the set is non-negative
     */
    public boolean isDescriptor() {
        return set >= 0;
    }

    /**
     * Tests whether this is a specialization constant location.
     *
     * @return true if so
     */
    public boolean isConstant() {
        return set == CONSTANTS_SET;
    }

    /**
     * Tests whether this is a macro location.
     *
     * @return true if so
     */
    public boolean isMacro() {
        return set == MACROS_SET;
    }

    /**
     * Tests whether this is the push constants location.
     *
     * @return true if so
     */
    public boolean isPushConstants() {
        return set == PUSH_CONSTANTS_SET;
    }

    /**
     * Tests whether a set number refers to a descriptor set.
     *
     * @param set set number
     * @return true if non-negative
     */
    public static boolean isDescriptorSet(int set) {
        return set >= 0;
    }

}
