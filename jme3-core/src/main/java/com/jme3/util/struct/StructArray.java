package com.jme3.util.struct;

import java.util.function.Function;

public interface StructArray <T extends Struct> extends StructField, Iterable<T> {

    @Override
    default void setupLayout(StructLayout layout) {
        setupLayout(layout, 1);
    }

    /**
     * Sets the layout of this array.
     *
     * @param layout layout to use
     * @param offsetAlignment alignment of the array stride (must be a power of 2)
     */
    void setupLayout(StructLayout layout, int offsetAlignment);

    T index(int i);

    T index(int i, T struct);

    int length();

    int stride();

    T getStruct();

    default <F extends StructField> FieldArray<F> field(Function<T, F> field) {
        return new FieldArray<>(this, i -> field.apply(index(i)));
    }

    default <V> ValueArray<V> values(Function<T, ValueField<V>> field) {
        return new ValueArray<>(this, i -> field.apply(index(i)));
    }

}
