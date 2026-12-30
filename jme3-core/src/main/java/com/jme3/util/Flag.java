package com.jme3.util;

import java.util.Iterator;

/**
 * Set of bit flags, implemented by enums whose constants are single bits and by combinations of
 * them.
 *
 * <p>Flags are immutable: methods that change the bits return a new flag.
 *
 * @param <T> type of the flags
 */
public interface Flag <T extends Flag> extends Iterable<Integer> {

    /**
     * Returns the bits of this flag.
     *
     * @return bits
     */
    int bits();

    /**
     * Returns the lowest set bit.
     *
     * @return lowest bit, or 0 if empty
     */
    default int lowestBit() {
        return Integer.lowestOneBit(bits());
    }

    /**
     * Returns the number of set bits.
     *
     * @return bit count
     */
    default int bitCount() {
        return Integer.bitCount(bits());
    }

    /**
     * Adds a flag.
     *
     * @param flag flag to add
     * @return combined flag
     */
    default Flag<T> add(Flag flag) {
        if (!contains(flag)) {
            return new FlagImpl<>(bits() | flag.bits());
        } else return this;
    }

    /**
     * Adds flags.
     *
     * @param flags flags to add
     * @return combined flag
     */
    default Flag<T> add(Flag... flags) {
        int result = bits();
        for (Flag f : flags) {
            result |= f.bits();
        }
        return new FlagImpl<>(result);
    }

    /**
     * Adds a flag if a condition holds.
     *
     * @param condition condition
     * @param flag flag to add
     * @return combined flag, or this flag
     */
    default Flag<T> addIf(boolean condition, Flag flag) {
        if (!condition) return this;
        else return add(flag);
    }

    /**
     * Adds flags if a condition holds.
     *
     * @param condition condition
     * @param flag flags to add
     * @return combined flag, or this flag
     */
    default Flag<T> addIf(boolean condition, Flag... flag) {
        if (!condition) return this;
        else return add(flag);
    }

    /**
     * Adds a flag if it is not null.
     *
     * @param flag flag to add, or null
     * @return combined flag, or this flag
     */
    default Flag<T> addNonNull(Flag flag) {
        if (flag == null) return this;
        else return add(flag);
    }

    /**
     * Removes a flag.
     *
     * @param flag flag to remove
     * @return remaining flag
     */
    default Flag<T> remove(Flag flag) {
        if (containsAny(flag)) {
            return new FlagImpl<>(bits() & ~flag.bits());
        } else return this;
    }

    /**
     * Removes flags.
     *
     * @param flags flags to remove
     * @return remaining flag
     */
    default Flag<T> remove(Flag... flags) {
        int result = bits();
        for (Flag f : flags) {
            result &= ~f.bits();
        }
        return new FlagImpl<>(result);
    }

    /**
     * Removes a flag if a condition holds.
     *
     * @param condition condition
     * @param flag flag to remove
     * @return remaining flag, or this flag
     */
    default Flag<T> removeIf(boolean condition, Flag flag) {
        if (condition) return remove(flag);
        else return this;
    }

    /**
     * Removes flags if a condition holds.
     *
     * @param condition condition
     * @param flag flags to remove
     * @return remaining flag, or this flag
     */
    default Flag<T> removeIf(boolean condition, Flag... flag) {
        if (condition) return remove(flag);
        else return this;
    }

    /**
     * Adds a flag if a condition holds, or removes it otherwise.
     *
     * @param condition condition
     * @param flag flag
     * @return resulting flag
     */
    default Flag<T> containOnlyIf(boolean condition, Flag flag) {
        if (condition) return add(flag);
        else return remove(flag);
    }

    /**
     * Adds flags if a condition holds, or removes them otherwise.
     *
     * @param condition condition
     * @param flag flags
     * @return resulting flag
     */
    default Flag<T> containOnlyIf(boolean condition, Flag... flag) {
        if (condition) return add(flag);
        else return remove(flag);
    }

    /**
     * Intersects with a flag.
     *
     * @param flag flag to intersect with
     * @return bits set in both
     */
    default Flag<T> and(Flag flag) {
        return new FlagImpl<>(bits() & flag.bits());
    }

    /**
     * Intersects with flags.
     *
     * @param flag flags to intersect with
     * @return bits set in all
     */
    default Flag<T> and(Flag... flag) {
        int bits = bits();
        for (Flag f : flag) {
            bits &= f.bits();
        }
        return new FlagImpl<>(bits);
    }

    /**
     * Intersects with bits.
     *
     * @param bits bits to intersect with
     * @return bits set in both
     */
    default Flag<T> and(int bits) {
        return new FlagImpl<>(bits() & bits);
    }

    /**
     * Tests whether every bit of a flag is set.
     *
     * @param flag flag
     * @return true if contained
     */
    default boolean contains(Flag flag) {
        return contains(flag.bits());
    }

    /**
     * Tests whether every bit of each flag is set.
     *
     * @param flags flags
     * @return true if all are contained
     */
    default boolean contains(Flag... flags) {
        for (Flag f : flags) {
            if (!contains(f)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Tests whether every given bit is set.
     *
     * @param bits bits
     * @return true if contained
     */
    default boolean contains(int bits) {
        return (bits() & bits) == bits;
    }

    /**
     * Tests whether any bit of a flag is set.
     *
     * @param flag flag
     * @return true if any bit is set
     */
    default boolean containsAny(Flag flag) {
        return containsAny(flag.bits());
    }

    /**
     * Tests whether any bit of any flag is set.
     *
     * @param flags flags
     * @return true if any bit is set
     */
    default boolean containsAny(Flag... flags) {
        for (Flag f : flags) {
            if (containsAny(f.bits())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Tests whether any of the given bits is set.
     *
     * @param bits bits
     * @return true if any bit is set
     */
    default boolean containsAny(int bits) {
        return (bits() & bits) > 0;
    }

    /**
     * Tests whether no bit is set.
     *
     * @return true if empty
     */
    default boolean isEmpty() {
        return bits() == 0;
    }

    /**
     * Tests whether this flag has exactly the bits of another.
     *
     * @param flag flag
     * @return true if equal
     */
    default boolean is(Flag flag) {
        return bits() == flag.bits();
    }

    /**
     * Tests whether this flag has exactly the given bits.
     *
     * @param bits bits
     * @return true if equal
     */
    default boolean is(int bits) {
        return bits() == bits;
    }

    @Override
    @Deprecated
    default Iterator<Integer> iterator() {
        return new IteratorImpl(bits());
    }

    /**
     * Creates a flag from bits.
     *
     * @param <T> type of the flags
     * @param bits bits
     * @return flag
     */
    static <T extends Flag> Flag<T> of(int bits) {
        return new FlagImpl<>(bits);
    }

    /**
     * Returns the empty flag.
     *
     * @param <T> type of the flags
     * @return empty flag
     */
    static <T extends Flag> Flag<T> empty() {
        return of(0);
    }

    /**
     * Combines flags.
     *
     * @param <T> type of the flags
     * @param flags flags to combine
     * @return combined flag
     */
    static <T extends Flag> Flag<T> of(Flag... flags) {
        return new FlagImpl<>(flags);
    }

    /**
     * Combines the bits of flags.
     *
     * @param flags flags, which may include null
     * @return combined bits
     */
    static int bitsOf(Flag... flags) {
        int result = 0;
        for (Flag f : flags) {
            result |= f.bits();
        }
        return result;
    }

    /**
     * Tests whether two flags have the same bits, either of which may be null.
     *
     * @param f1 first flag
     * @param f2 second flag
     * @return true if both are null or have equal bits
     */
    static boolean equals(Flag f1, Flag f2) {
        return f1 == f2 || (f1 != null && f2 != null && f1.is(f2));
    }

    /**
     * Combines flags, ignoring null ones.
     *
     * @param <T> type of the flags
     * @param flags flags to combine
     * @return combined flag
     */
    static <T extends Flag> Flag<T> combine(Flag... flags) {
        int bits = 0;
        for (Flag f : flags) {
            if (f != null) bits |= f.bits();
        }
        return of(bits);
    }

    /**
     * Flag holding arbitrary bits.
     *
     * @param <T> type of the flags
     */
    class FlagImpl <T extends Flag> implements Flag<T> {

        private final int bits;

        /**
         * Creates a flag from bits.
         *
         * @param bits bits
         */
        public FlagImpl(int bits) {
            this.bits = bits;
        }

        /**
         * Creates a flag combining others.
         *
         * @param flags flags to combine
         */
        public FlagImpl(Flag... flags) {
            this.bits = bitsOf(flags);
        }

        @Override
        public int bits() {
            return bits;
        }

    }

    /**
     * Iterator over the indices of set bits.
     */
    @Deprecated
    class IteratorImpl implements Iterator<Integer> {

        private int bits;

        /**
         * Creates an iterator.
         *
         * @param bits bits to iterate
         */
        public IteratorImpl(int bits) {
            this.bits = bits;
        }

        @Override
        public boolean hasNext() {
            return bits != 0;
        }

        @Override
        public Integer next() {
            int bit = Integer.lowestOneBit(bits);
            bits &= ~bit;
            return bit;
        }

    }

}
