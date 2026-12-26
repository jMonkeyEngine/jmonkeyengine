package com.jme3.util.struct;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.function.IntFunction;

public class ValueArray <T> extends FieldArray<ValueField<T>> {

    public ValueArray(StructArray<? extends Struct> array, IntFunction<ValueField<T>> field) {
        super(array, field);
    }

    public T get(int i, @Nullable T store) {
        return index(i).get(store);
    }

    public void set(int i, T value) {
        index(i).set(value);
    }

}
