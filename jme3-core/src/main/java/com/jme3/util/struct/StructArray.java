package com.jme3.util.struct;

import com.jme3.vulkan.buffer.GpuBuffer;

import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

public interface StructArray <T extends Struct> extends StructField, Iterable<T> {

    static <T extends Std140Struct> StructArray<T> std140(int length, T struct) {
        return new SingletonStructArray<>(length, Float.BYTES * 4, struct);
    }

    static <T extends Std430Struct> StructArray<T> std430(int length, T struct) {
        return new SingletonStructArray<>(length, Float.BYTES, struct);
    }

    static <T extends OptimalStruct> StructArray<T> optimal(int length, T struct) {
        return new SingletonStructArray<>(length, 1, struct);
    }

    static <T extends Std140Struct> StructArray<ConcurrentElement<T>> std140(int length, Supplier<T> struct) {
        return new ConcurrentStructArray<>(length, Float.BYTES * 4, struct);
    }

    static <T extends Std430Struct> StructArray<ConcurrentElement<T>> std430(int length, Supplier<T> struct) {
        return new ConcurrentStructArray<>(length, Float.BYTES, struct);
    }

    static <T extends OptimalStruct> StructArray<ConcurrentElement<T>> optimal(int length, Supplier<T> struct) {
        return new ConcurrentStructArray<>(length, 1, struct);
    }

    static <T extends Std140Struct> StructList<T> listStd140(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        return new StructList<>(struct, initialCapacity, Float.BYTES * 4, bufferFactory);
    }

    static <T extends Std430Struct> StructList<T> listStd430(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        return new StructList<>(struct, initialCapacity, Float.BYTES, bufferFactory);
    }

    static <T extends OptimalStruct> StructList<T> listOptimal(T struct, int initialCapacity, IntFunction<GpuBuffer> bufferFactory) {
        return new StructList<>(struct, initialCapacity, 1, bufferFactory);
    }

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
