package com.jme3.util.struct;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/**
 * Struct array whose elements can be accessed concurrently: {@link #index(int)} binds a struct of
 * its own to each element, which returns to a pool for reuse when closed.
 *
 * @param <T> struct type
 */
public class ConcurrentStructArray <T extends Struct> extends SingletonStructArray<ConcurrentElement<T>> {

    private final Supplier<T> factory;
    private final Queue<ConcurrentElement<T>> available = new ConcurrentLinkedQueue<>();

    /**
     * Creates an array.
     *
     * @param length number of elements
     * @param strideAlignment alignment of each element, in bytes
     * @param factory creates the structs of new elements
     */
    public ConcurrentStructArray(int length, int strideAlignment, Supplier<T> factory) {
        super(length, strideAlignment, new ConcurrentElement<>(factory.get(), e -> {}));
        this.factory = factory;
    }

    @Override
    public ConcurrentElement<T> index(int i) {
        if (i >= length()) {
            throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + length());
        }
        ConcurrentElement<T> struct = available.poll();
        if (struct == null) {
            struct = new ConcurrentElement<>(factory.get(), this::releaseElement);
        }
        struct.bind(binding.getBuffer(), binding.getOffset() + stride() * i);
        return struct;
    }

    private void releaseElement(ConcurrentElement<T> el) {
        available.add(el);
    }

}
