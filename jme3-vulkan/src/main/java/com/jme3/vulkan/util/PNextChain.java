package com.jme3.vulkan.util;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Struct;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongFunction;

/**
 * Chain of Vulkan structs linked through their {@code pNext} pointers, such as feature structs,
 * each reachable by its type. A chain may hold only one struct of each type, and the most recently
 * added struct is the head.
 */
public class PNextChain {

    private final Queue<LongFunction<? extends Struct>> contructors = new LinkedList<>();
    private final Map<Class, Struct> chain = new HashMap<>();
    private Struct head;

    /**
     * Creates a new chain with newly constructed structs of the same types, in the same order.
     *
     * @return new chain
     */
    public PNextChain copyStructure() {
        PNextChain copy = new PNextChain();
        for (LongFunction<? extends Struct> c : contructors) {
            copy.add(c);
        }
        return copy;
    }

    /**
     * Adds a struct at the head of the chain.
     *
     * @param <T> struct type
     * @param constructor creates the struct, given the address of the current head as its {@code
     *     pNext}
     * @return added struct
     * @throws IllegalArgumentException if the chain already has a struct of the same type
     */
    public <T extends Struct> T add(LongFunction<T> constructor) {
        contructors.add(constructor);
        T s;
        head = s = constructor.apply(head != null ? head.address() : MemoryUtil.NULL);
        if (chain.put(head.getClass(), head) != null) {
            throw new IllegalArgumentException("Duplicate struct type in pnext chain.");
        }
        return s;
    }

    /**
     * Returns the struct of a type.
     *
     * @param <T> struct type
     * @param type struct class
     * @return struct, or null if the chain has none
     */
    @SuppressWarnings("unchecked")
    public <T extends Struct> T get(Class<T> type) {
        return (T)chain.get(type);
    }

    /**
     * Applies a function to the struct of a type, if present.
     *
     * @param <T> result type
     * @param <S> struct type
     * @param type struct class
     * @param def result if the chain has no such struct
     * @param onExists computes the result from the struct
     * @return result
     */
    @SuppressWarnings("unchecked")
    public <T, S extends Struct> T get(Class<S> type, T def, Function<S, T> onExists) {
        Struct s = chain.get(type);
        return s != null ? onExists.apply((S)s) : def;
    }

    /**
     * Passes the struct of a type to a consumer, if present.
     *
     * @param <T> struct type
     * @param type struct class
     * @param onExists receives the struct
     */
    @SuppressWarnings("unchecked")
    public <T extends Struct> void get(Class<T> type, Consumer<T> onExists) {
        Struct s = chain.get(type);
        if (s != null) onExists.accept((T)s);
    }

    /**
     * Returns the head of the chain.
     *
     * @return head struct, or null if empty
     */
    public Struct getHead() {
        return head;
    }

    /**
     * Returns the number of structs.
     *
     * @return struct count
     */
    public int size() {
        return chain.size();
    }

    /**
     * Tests whether the chain is empty.
     *
     * @return true if empty
     */
    public boolean isEmpty() {
        return chain.isEmpty();
    }

    /**
     * Frees every struct and clears the chain.
     */
    public void free() {
        for (Struct s : chain.values()) {
            s.free();
        }
        clear();
    }

    /**
     * Clears the chain without freeing its structs.
     */
    public void clear() {
        chain.clear();
        contructors.clear();
        head = null;
    }

    /**
     * Returns a read-only view of the chain.
     *
     * @return read-only chain
     */
    public PNextChain getReadOnly() {
        return new ReadOnlyChain(this);
    }

    private static class ReadOnlyChain extends PNextChain {

        private final PNextChain delegate;

        private ReadOnlyChain(PNextChain delegate) {
            this.delegate = delegate;
        }

        @Override
        public PNextChain copyStructure() {
            return delegate.copyStructure();
        }

        @Override
        public <T extends Struct> T add(LongFunction<T> constructor) {
            throw new UnsupportedOperationException("Cannot add to read-only pnext chain.");
        }

        @Override
        public <T extends Struct> T get(Class<T> type) {
            return delegate.get(type);
        }

        @Override
        public Struct getHead() {
            return delegate.getHead();
        }

        @Override
        public int size() {
            return delegate.size();
        }

        @Override
        public boolean isEmpty() {
            return delegate.isEmpty();
        }

        @Override
        public void free() {
            throw new UnsupportedOperationException("Cannot free read-only pnext chain.");
        }

        @Override
        public void clear() {
            throw new UnsupportedOperationException("Cannot clear read-only pnext chain.");
        }

    }

}
