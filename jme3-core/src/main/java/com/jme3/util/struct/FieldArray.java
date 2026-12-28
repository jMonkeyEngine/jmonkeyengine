package com.jme3.util.struct;

import java.util.Iterator;
import java.util.function.IntFunction;

/**
 * One field of every element of a {@link StructArray}, accessed by element index.
 *
 * @param <E> field type
 */
public class FieldArray <E extends StructField> implements Iterable<E> {

    private final StructArray<? extends Struct> array;
    private final IntFunction<E> field;

    /**
     * Creates a field array.
     *
     * @param array struct array holding the field
     * @param field gets the field of the element at an index
     */
    public FieldArray(StructArray<? extends Struct> array, IntFunction<E> field) {
        this.array = array;
        this.field = field;
    }

    /**
     * Returns the struct array.
     *
     * @return struct array
     */
    public StructArray<? extends Struct> getStructArray() {
        return array;
    }

    /**
     * Returns the field of an element.
     *
     * @param i element index
     * @return field of the element
     */
    public E index(int i) {
        return field.apply(i);
    }

    /**
     * Returns the number of elements.
     *
     * @return length of the struct array
     */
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

    /**
     * Views the fields as value fields.
     *
     * @param <V> value type of the fields
     * @return value array
     */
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
