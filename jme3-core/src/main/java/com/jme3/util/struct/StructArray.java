package com.jme3.util.struct;

import com.jme3.buffer.GpuBuffer;

import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * Array of structs in a buffer. Elements are accessed through struct views bound to their place in
 * the buffer.
 *
 * @param <T> struct type
 */
public interface StructArray <T extends Struct> extends StructField, Iterable<T> {

    /**
     * Creates a std140 array viewed through one struct.
     *
     * @param <T> struct type
     * @param length number of elements
     * @param struct reusable view of the elements
     * @return struct array
     */
    static <T extends Std140Struct> StructArray<T> std140(int length, T struct) {
        return new SingletonStructArray<>(length, Float.BYTES * 4, struct);
    }

    /**
     * Creates a std430 array viewed through one struct.
     *
     * @param <T> struct type
     * @param length number of elements
     * @param struct reusable view of the elements
     * @return struct array
     */
    static <T extends Std430Struct> StructArray<T> std430(int length, T struct) {
        return new SingletonStructArray<>(length, Float.BYTES, struct);
    }

    /**
     * Creates a tightly packed array viewed through one struct.
     *
     * @param <T> struct type
     * @param length number of elements
     * @param struct reusable view of the elements
     * @return struct array
     */
    static <T extends OptimalStruct> StructArray<T> optimal(int length, T struct) {
        return new SingletonStructArray<>(length, 1, struct);
    }

    /**
     * Creates a std140 array whose elements can be accessed concurrently.
     *
     * @param <T> struct type
     * @param length number of elements
     * @param struct creates the structs of elements
     * @return struct array
     */
    static <T extends Std140Struct> StructArray<ConcurrentElement<T>> std140(int length, Supplier<T> struct) {
        return new ConcurrentStructArray<>(length, Float.BYTES * 4, struct);
    }

    /**
     * Creates a std430 array whose elements can be accessed concurrently.
     *
     * @param <T> struct type
     * @param length number of elements
     * @param struct creates the structs of elements
     * @return struct array
     */
    static <T extends Std430Struct> StructArray<ConcurrentElement<T>> std430(int length, Supplier<T> struct) {
        return new ConcurrentStructArray<>(length, Float.BYTES, struct);
    }

    /**
     * Creates a tightly packed array whose elements can be accessed concurrently.
     *
     * @param <T> struct type
     * @param length number of elements
     * @param struct creates the structs of elements
     * @return struct array
     */
    static <T extends OptimalStruct> StructArray<ConcurrentElement<T>> optimal(int length, Supplier<T> struct) {
        return new ConcurrentStructArray<>(length, 1, struct);
    }

    /**
     * Creates a growable std140 array.
     *
     * @param <T> struct type
     * @param struct reusable view of the elements
     * @param initialCapacity elements the initial buffer has room for
     * @param bufferFactory allocates a buffer of a given byte capacity
     * @return struct list
     */
    static <T extends Std140Struct> StructList<T> listStd140(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        return new StructList<>(struct, initialCapacity, Float.BYTES * 4, bufferFactory);
    }

    /**
     * Creates a growable std430 array.
     *
     * @param <T> struct type
     * @param struct reusable view of the elements
     * @param initialCapacity elements the initial buffer has room for
     * @param bufferFactory allocates a buffer of a given byte capacity
     * @return struct list
     */
    static <T extends Std430Struct> StructList<T> listStd430(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        return new StructList<>(struct, initialCapacity, Float.BYTES, bufferFactory);
    }

    /**
     * Creates a growable, tightly packed array.
     *
     * @param <T> struct type
     * @param struct reusable view of the elements
     * @param initialCapacity elements the initial buffer has room for
     * @param bufferFactory allocates a buffer of a given byte capacity
     * @return struct list
     */
    static <T extends OptimalStruct> StructList<T> listOptimal(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        return new StructList<>(struct, initialCapacity, 1, bufferFactory);
    }

    /**
     * Creates a growable array with the layout of a struct's class.
     *
     * @param <T> struct type
     * @param struct reusable view of the elements, a std140, std430 or optimal struct
     * @param initialCapacity elements the initial buffer has room for
     * @param bufferFactory allocates a buffer of a given byte capacity
     * @return struct list
     */
    @SuppressWarnings("unchecked")
    static <T extends Struct> StructList<T> list(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        if (struct instanceof Std140Struct) {
            return (StructList<T>)listStd140((Std140Struct)struct, initialCapacity, bufferFactory);
        } else if (struct instanceof Std430Struct) {
            return (StructList<T>)listStd430((Std430Struct)struct, initialCapacity, bufferFactory);
        } else if (struct instanceof OptimalStruct) {
            return (StructList<T>)listOptimal((OptimalStruct)struct, initialCapacity, bufferFactory);
        }
        throw new UnsupportedOperationException("Struct type not auto-detected: " + struct.getClass());
    }

    /**
     * Returns a struct bound to an element.
     *
     * @param i element index
     * @return struct view of the element
     */
    T index(int i);

    /**
     * Binds a struct to an element.
     *
     * @param i element index
     * @param struct struct to bind
     * @return {@code struct}
     */
    T index(int i, T struct);

    /**
     * Returns the number of elements.
     *
     * @return length
     */
    int length();

    /**
     * Returns the distance between elements.
     *
     * @return stride in bytes
     */
    int stride();

    /**
     * Returns the prototype struct, which determines the element layout.
     *
     * @return struct
     */
    T getStruct();

    /**
     * Views one field of every element.
     *
     * @param <F> field type
     * @param field gets the field from a struct
     * @return field array
     */
    default <F extends StructField> FieldArray<F> field(Function<T, F> field) {
        return new FieldArray<>(this, i -> field.apply(index(i)));
    }

    /**
     * Views one value field of every element.
     *
     * @param <V> value type
     * @param field gets the field from a struct
     * @return value array
     */
    default <V> ValueArray<V> values(Function<T, ValueField<V>> field) {
        return new ValueArray<>(this, i -> field.apply(index(i)));
    }

}
