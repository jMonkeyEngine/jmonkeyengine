package com.jme3.util;

import java.util.Iterator;

/**
 * Iterator over an array, which is also iterable as itself.
 *
 * @param <T> element type
 */
public class ArrayIterator <T> implements Iterable<T>, Iterator<T> {

    private final T[] array;
    private int index = 0;

    /**
     * Creates an iterator over an array.
     *
     * @param array array to iterate
     */
    @SafeVarargs
    public ArrayIterator(T... array) {
        this.array = array;
    }

    @Override
    public Iterator<T> iterator() {
        return this;
    }

    @Override
    public boolean hasNext() {
        return index < array.length;
    }

    @Override
    public T next() {
        return array[index++];
    }

}
