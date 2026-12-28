package com.jme3.util.struct;

import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;

/**
 * A runtime-sized array, such as GLSL's {@code mat4 matrices[]}, which can only be the last member
 * of a shader storage block. Its length is determined by the bound buffer, so it occupies no bytes
 * in its struct and cannot be read or written through it: its elements are written through a
 * {@link StructArray} of the {@link #getElement() element} instead, laid out as the block lays
 * them out.
 *
 * @param <E> element type: a field, such as {@code Std430Struct.Mat4Field}, or a struct
 */
public class RuntimeArrayField <E extends StructField> implements StructField {

    private final E element;
    private Struct root;
    private int rootOffset;

    /**
     * Creates a runtime-sized array.
     *
     * @param element prototype of the elements, which determines their type and alignment; its
     *                class needs a no-arg constructor for its elements to be used in shaders
     */
    public RuntimeArrayField(E element) {
        this.element = element;
    }

    /**
     * Returns the prototype element.
     *
     * @return prototype of the elements
     */
    public E getElement() {
        return element;
    }

    @Override
    public int alignment() {
        return Math.max(element.alignment(), 1);
    }

    /**
     * @return zero, since a runtime-sized array occupies no bytes in its struct
     */
    @Override
    public int size() {
        return 0;
    }

    @Override
    public void bindToRoot(Struct root, int offset) {
        this.root = root;
        this.rootOffset += offset;
    }

    /**
     * @return byte offset of the array's first element within the root struct
     */
    @Override
    public int rootStructOffset() {
        return rootOffset;
    }

    @Override
    public void bind(GpuBuffer buffer, int offset) {}

    @Override
    public void unbind() {}

    @Override
    public DataBuffer cache() {
        throw new UnsupportedOperationException("Runtime-sized arrays have no storage in their struct.");
    }

    @Override
    public GpuBuffer getBuffer() {
        return root == null ? null : root.getBuffer();
    }

    /**
     * @return byte offset of the array's first element in the root struct's buffer, or zero if
     *         this array is not part of a struct
     */
    @Override
    public int offset() {
        return root == null ? 0 : root.offset() + rootOffset;
    }

}
