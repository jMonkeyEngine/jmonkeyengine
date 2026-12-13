package com.jme3.util.struct;

import java.util.Iterator;
import java.util.function.IntFunction;

public class FieldArray <E extends StructField> implements Iterable<E> {

    private final StructArray<? extends Struct> array;
    private final IntFunction<E> field;

    public FieldArray(StructArray<? extends Struct> array, IntFunction<E> field) {
        this.array = array;
        this.field = field;
    }

    public StructArray<? extends Struct> getStructArray() {
        return array;
    }

    public E index(int i) {
        return field.apply(i);
    }

    public int length() {
        return array.length();
    }

    /**
     * Gets the byte offset of this array's field within one element of the underlying
     * {@link #getStructArray()}, via {@link Struct#getFieldOffset}.
     *
     * @return byte offset of this array's field within its struct
     */
    public int offset() {
        return array.getStruct().getFieldOffset(field.apply(0));
    }

    @SuppressWarnings("unchecked")
    public <V> ValueArray<V> values() {
        return new ValueArray<>(array, (IntFunction<ValueField<V>>)field);
    }

    @Override
    public Iterator<E> iterator() {
        return new IteratorImpl();
    }

    private class IteratorImpl implements Iterator<E> {

        private int index = 0;

        @Override
        public boolean hasNext() {
            return index < array.length();
        }

        @Override
        public E next() {
            return index(index++);
        }

    }

}
