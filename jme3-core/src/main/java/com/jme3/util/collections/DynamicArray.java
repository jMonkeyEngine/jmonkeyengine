package com.jme3.util.collections;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * Collection that behaves like a standard array, except it resizes to meet
 * requests that fall outside its current allocated range.
 *
 * @param <T> element type
 */
public interface DynamicArray <T> {

    /**
     * Sets an element, growing the array if needed.
     *
     * @param i index
     * @param v value, or null to clear
     */
    void set(int i, T v);

    /**
     * Returns an element.
     *
     * @param i index
     * @return value, or null if unset
     */
    T get(int i);

    /**
     * Tests whether an element is unset.
     *
     * @param i index
     * @return true if unset
     */
    boolean isNull(int i);

    /**
     * Returns the index of a value.
     *
     * @param v value, or null for the first unset index
     * @return index, or -1 if not found
     */
    int indexOf(T v);

    /**
     * Returns an element, setting it from a supplier first if unset.
     *
     * @param i index
     * @param compute supplies the value
     * @return value
     */
    default T computeIfNull(int i, Supplier<T> compute) {
        T v = get(i);
        if (v == null) {
            set(i, v = compute.get());
        }
        return v;
    }

    /**
     * Returns an element, setting it from a function of the index first if unset.
     *
     * @param i index
     * @param compute computes the value from the index
     * @return value
     */
    default T computeIfNull(int i, IntFunction<T> compute) {
        T v = get(i);
        if (v == null) {
            set(i, v = compute.apply(i));
        }
        return v;
    }

    /**
     * Sets an element from a supplier if it is unset.
     *
     * @param i index
     * @param compute supplies the value
     * @return true if the element was set
     */
    default boolean fillIfNull(int i, Supplier<T> compute) {
        if (isNull(i)) {
            set(i, compute.get());
            return true;
        }
        return false;
    }

    /**
     * Sets an element from a function of the index if it is unset.
     *
     * @param i index
     * @param compute computes the value from the index
     * @return true if the element was set
     */
    default boolean fillIfNull(int i, IntFunction<T> compute) {
        if (isNull(i)) {
            set(i, compute.apply(i));
            return true;
        }
        return false;
    }

    /**
     * Unsets an element, passing its old value to a consumer.
     *
     * @param i index
     * @param consume receives the old value
     * @return true if the element was set
     */
    default boolean clear(int i, Consumer<T> consume) {
        T v = get(i);
        if (v != null) {
            set(i, null);
            consume.accept(v);
            return true;
        }
        return false;
    }

    /**
     * Unsets an element, passing its index and old value to a consumer.
     *
     * @param i index
     * @param consume receives the index and old value
     * @return true if the element was set
     */
    default boolean clear(int i, BiConsumer<Integer, T> consume) {
        T v = get(i);
        if (v != null) {
            set(i, null);
            consume.accept(i, v);
            return true;
        }
        return false;
    }

}
