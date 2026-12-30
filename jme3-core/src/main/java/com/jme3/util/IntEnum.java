package com.jme3.util;

import java.util.Objects;

/**
 * Wrapper over an integer enum to enforce type safety.
 *
 * @param <T> type to enforce on the enum
 */
public interface IntEnum <T extends IntEnum> {

    /**
     * Returns the integer value.
     *
     * @return value
     */
    int getEnum();

    /**
     * Tests whether another enum has the same value.
     *
     * @param other other enum, or null
     * @return true if the values are equal
     */
    default boolean is(IntEnum other) {
        return other != null && is(other.getEnum());
    }

    /**
     * Tests whether this enum has a value.
     *
     * @param value value
     * @return true if equal
     */
    default boolean is(int value) {
        return getEnum() == value;
    }

    /**
     * Returns an enum, or a default if it is null.
     *
     * @param <T> enum type
     * @param intEnum enum, or null
     * @param defEnum default
     * @return {@code intEnum} or {@code defEnum}
     */
    static <T extends IntEnum> IntEnum<T> get(IntEnum<T> intEnum, IntEnum<T> defEnum) {
        return intEnum != null ? intEnum : defEnum;
    }

    /**
     * Returns the value of an enum, or a default if it is null.
     *
     * @param intEnum enum, or null
     * @param defEnum default value
     * @return value
     */
    static int get(IntEnum intEnum, int defEnum) {
        return intEnum != null ? intEnum.getEnum() : defEnum;
    }

    /**
     * Wraps an integer value.
     *
     * @param <T> enum type
     * @param intEnum value
     * @return enum
     */
    static <T extends IntEnum> IntEnum<T> of(int intEnum) {
        return new EnumImpl<>(intEnum);
    }

    /**
     * Tests whether two enums have the same value, either of which may be null.
     *
     * @param e1 first enum
     * @param e2 second enum
     * @return true if both are null or have equal values
     */
    static boolean is(IntEnum e1, IntEnum e2) {
        return e1 == e2 || (e1 != null && e1.is(e2));
    }

    /**
     * Enum holding an arbitrary value.
     *
     * @param <T> enum type
     */
    class EnumImpl <T extends IntEnum> implements IntEnum<T> {

        private final int intEnum;

        /**
         * Creates an enum.
         *
         * @param intEnum value
         */
        public EnumImpl(int intEnum) {
            this.intEnum = intEnum;
        }

        @Override
        public int getEnum() {
            return intEnum;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof IntEnum)) return false;
            IntEnum<?> that = (IntEnum<?>) o;
            return intEnum == that.getEnum();
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(intEnum);
        }

    }

}
