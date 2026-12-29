package com.jme3.util.struct;

import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;

import java.util.List;
import java.util.function.Consumer;

/**
 * Concurrent element of a struct array.
 *
 * @param <T> struct type
 */
public class ConcurrentElement <T extends Struct> extends Struct implements AutoCloseable {

    private final T struct;
    private final Consumer<ConcurrentElement<T>> release;
    private long layoutVersion = -1;

    /**
     * Creates a concurrent element.
     *
     * @param struct struct the element wraps
     * @param release called when the element is closed
     */
    public ConcurrentElement(T struct, Consumer<ConcurrentElement<T>> release) {
        this.struct = struct;
        this.release = release;
    }

    @Override
    protected int getStructAlignment(int minAlignment) {
        return struct.getStructAlignment(minAlignment);
    }

    @Override
    protected int getStructSize(int alignment, int minSize) {
        return struct.getStructSize(alignment, minSize);
    }

    @Override
    public void close() {
        release.accept(this);
    }

    @Override
    public void bindToRoot(Struct root, int offset) {
        struct.bindToRoot(root, offset);
    }

    @Override
    public int rootStructOffset() {
        return struct.rootStructOffset();
    }

    @Override
    public void bind(GpuBuffer buffer, int offset) {
        struct.bind(buffer, offset);
    }

    @Override
    public void unbind() {
        struct.unbind();
    }

    @Override
    public DataBuffer cache() {
        return struct.cache();
    }

    @Override
    public GpuBuffer getBuffer() {
        return struct.getBuffer();
    }

    @Override
    public int offset() {
        return struct.offset();
    }

    @Override
    public int alignment() {
        return struct.alignment();
    }

    @Override
    public int size() {
        return struct.size();
    }

    @Override
    public List<StructField> getFields() {
        return struct.getFields();
    }

    /**
     * Returns the wrapped struct.
     *
     * @return struct
     */
    public T get() {
        return struct;
    }

}
