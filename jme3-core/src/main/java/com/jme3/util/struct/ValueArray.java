package com.jme3.util.struct;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.function.IntFunction;

/**
 * One value field of every element of a {@link StructArray}, read and written by element index.
 *
 * @param <T> value type
 */
public class ValueArray <T> extends FieldArray<ValueField<T>> {

    /**
     * Creates a value array.
     *
     * @param array struct array holding the field
     * @param field gets the field of the element at an index
     */
    public ValueArray(StructArray<? extends Struct> array, IntFunction<ValueField<T>> field) {
        super(array, field);
    }

    /**
     * Reads the value of an element.
     *
     * @param i element index
     * @param store object to read into, or null
     * @return value
     */
    public T get(int i, @Nullable T store) {
        return index(i).get(store);
    }

    /**
     * Writes the value of an element.
     *
     * @param i element index
     * @param value value to write
     */
    public void set(int i, T value) {
        index(i).set(value);
    }

}
