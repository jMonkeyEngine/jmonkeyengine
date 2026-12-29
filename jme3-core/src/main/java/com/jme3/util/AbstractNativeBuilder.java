package com.jme3.util;

import org.lwjgl.system.MemoryStack;

/**
 * Builder of a native object whose temporary allocations come from a {@link
 * org.lwjgl.system.MemoryStack} frame, pushed when the builder is created and popped by {@link
 * #build()}.
 *
 * @param <T> type of the object built
 */
public abstract class AbstractNativeBuilder <T> {

    /** Stack frame for temporary allocations, popped by {@link #build()}. */
    protected final MemoryStack stack = MemoryStack.stackPush();

    /**
     * Builds the object and pops the stack frame. Must be called once.
     *
     * @return the object
     */
    public T build() {
        T obj = construct();
        stack.pop();
        return obj;
    }

    /**
     * Creates the object, using {@link #stack} for temporary allocations.
     *
     * @return the object
     */
    protected abstract T construct();

}
