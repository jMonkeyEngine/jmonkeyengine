package com.jme3.util.struct;

import com.jme3.math.FastMath;
import com.jme3.vulkan.buffer.BufferBindingInfo;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;

import java.util.Iterator;

public class SingletonStructArray <T extends Struct> implements StructArray<T> {

    private final int length, stride;
    private final T struct;
    protected final BufferBindingInfo binding = new BufferBindingInfo();
    private Struct root;
    private int rootOffset;

    public SingletonStructArray(int length, int strideAlignment, T struct) {
        this.length = length;
        this.struct = struct;
        this.stride = FastMath.alignToPowerOfTwo(struct.size(), strideAlignment);
    }

    /**
     * Makes this array a member of {@code root}: from then on it is positioned by its root's
     * binding instead of its own. Elements stay root structs of their own, bound to their slot by
     * {@link #index(int)}.
     */
    @Override
    public void bindToRoot(Struct root, int offset) {
        this.root = root;
        this.rootOffset += offset;
    }

    @Override
    public int rootStructOffset() {
        return rootOffset;
    }

    @Override
    public void bind(GpuBuffer buffer, int offset) {
        assert root == null : "Struct members are bound through their root struct.";
        struct.bind(buffer, offset);
        binding.setBuffer(buffer);
        binding.setOffset(offset);
        binding.setLimit(offset + stride * length);
    }

    @Override
    public void unbind() {
        assert root == null : "Struct members are unbound through their root struct.";
        binding.unbind();
        struct.unbind();
    }

    @Override
    public DataBuffer cache() {
        return root == null ? binding.cache() : root.getBuffer().cache().region(offset(), size());
    }

    @Override
    public GpuBuffer getBuffer() {
        return root == null ? binding.getBuffer() : root.getBuffer();
    }

    @Override
    public int offset() {
        return root == null ? binding.getOffset() : root.offset() + rootOffset;
    }

    @Override
    public int alignment() {
        return struct.alignment();
    }

    @Override
    public int size() {
        return struct.alignedSize() * length;
    }

    @Override
    public T index(int i) {
        if (i >= length) {
            throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + length);
        }
        struct.bind(getBuffer(), offset() + stride * i);
        return struct;
    }

    @Override
    public T index(int i, T struct) {
        if (i >= length) {
            throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + length);
        }
        struct.bind(getBuffer(), offset() + stride * i);
        return struct;
    }

    @Override
    public int length() {
        return length;
    }

    @Override
    public int stride() {
        return stride;
    }

    @Override
    public T getStruct() {
        return struct;
    }

    @Override
    public Iterator<T> iterator() {
        return new IteratorImpl();
    }

    private class IteratorImpl implements Iterator<T> {

        private int index = 0;

        @Override
        public boolean hasNext() {
            return index < length;
        }

        @Override
        public T next() {
            return index(index++);
        }

    }

}
