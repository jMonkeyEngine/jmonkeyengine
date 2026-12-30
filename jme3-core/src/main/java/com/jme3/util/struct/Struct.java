package com.jme3.util.struct;

import com.jme3.math.FastMath;
import com.jme3.buffer.BufferBindingInfo;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Defines the layout of properties in native memory. In contrast to traditional struct patterns,
 * {@code Struct} does not directly contain any data. Rather, it dictates how the data is read from
 * and written to memory. This design allows a single Struct instance to be used to read and write
 * data from multiple memory locations instead of needing a seperate instance for each unique memory
 * location.
 *
 * <p>Struct fields are expected to be added sometime during initialization through {@link #add(StructField[])}
 * and at no other point. Adding or altering fields post-initialization can result in undefined behavior.</p>
 *
 * <p>The precise layout represented by a Struct is determined by assigning {@link FieldDescription} to each
 * member field depending on their type from a specific {@link StructLayout}. Structs (unless otherwise
 * stated by an implementation) are initialized without a StructLayout assigned. Attempting to access
 * statistics or fields of a struct without a layout results in undefined behavior.</p>
 */
public abstract class Struct implements StructField {

    private final List<StructField> fields = new ArrayList<>();
    private final BufferBindingInfo binding = new BufferBindingInfo();
    private int runningAlignment;
    private int runningFieldOffset;
    private int alignment, size;
    private Struct root = this;
    private int rootOffset;

    /**
     * Makes {@code root} the root of this struct and its fields, and moves them {@code offset}
     * bytes further into it. Offsets accumulate: each struct this one is nested in adds the
     * offset of its child, so a field's offset ends up relative to the outermost struct.
     *
     * @param root outermost struct, the one that is bound to buffers
     * @param offset byte offset of this struct within its parent
     */
    @Override
    public void bindToRoot(Struct root, int offset) {
        this.root = root;
        this.rootOffset += offset;
        for (StructField f : fields) {
            f.bindToRoot(root, offset);
        }
    }

    @Override
    public int rootStructOffset() {
        return rootOffset;
    }

    /**
     * Tests whether this is a root struct.
     *
     * @return true if this struct is not nested in another, so it can be bound to buffers
     */
    public boolean isRoot() {
        return root == this;
    }

    /**
     * Gets the alignment of this struct from the greatest alignment of its fields. Subclasses
     * with a fixed layout, such as {@link Std430Struct}, override this to ignore {@code layout}.
     *
     * @param minAlignment greatest alignment of this struct's fields
     * @return alignment of this struct
     */
    protected abstract int getStructAlignment(int minAlignment);

    /**
     * Gets the size of this struct from the end of its last field. Subclasses with a fixed
     * layout, such as {@link Std430Struct}, override this to ignore {@code layout}.
     *
     * @param alignment alignment of this struct, from {@link #getStructAlignment}
     * @param minSize end of this struct's last field
     * @return size of this struct
     */
    protected abstract int getStructSize(int alignment, int minSize);

    @Override
    public void bind(GpuBuffer buffer, int offset) {
        assert root == this : "Nested structs are bound through their root struct.";
        binding.setBuffer(buffer);
        binding.setOffset(offset);
        binding.setLimit(offset + size);
    }

    @Override
    public void unbind() {
        assert root == this : "Nested structs are unbound through their root struct.";
        binding.unbind();
    }

    @Override
    public DataBuffer cache() {
        return root == this ? binding.cache() : root.getBuffer().cache().region(offset(), size);
    }

    @Override
    public GpuBuffer getBuffer() {
        return root == this ? binding.getBuffer() : root.getBuffer();
    }

    @Override
    public int offset() {
        return root == this ? binding.getOffset() : root.offset() + rootOffset;
    }

    @Override
    public int alignment() {
        return alignment;
    }

    @Override
    public int size() {
        return size;
    }

    /**
     * Adds fields to the struct, in order.
     *
     * @param fields fields to add
     */
    protected final void add(StructField... fields) {
        for (StructField f : fields) {
            add(f);
        }
    }

    /**
     * Adds a field to the struct, after those added before it.
     *
     * @param <F> field type
     * @param field field to add
     * @return {@code field}
     * @throws IllegalStateException if the struct is bound
     */
    protected final <F extends StructField> F add(F field) {
        if (binding.isBound()) {
            throw new IllegalStateException("Unable to add fields while bound.");
        }
        assert !isNested(field) : field + " is already a field of another struct.";
        // the running values are the unpadded layout of the fields so far; the struct's own
        // alignment and size are derived from them by the layout, never from each other
        runningFieldOffset = FastMath.alignToPowerOfTwo(runningFieldOffset, field.alignment());
        field.bindToRoot(this, runningFieldOffset);
        runningAlignment = Math.max(runningAlignment, field.alignment());
        alignment = getStructAlignment(runningAlignment);
        size = getStructSize(alignment, runningFieldOffset += field.size());
        fields.add(field);
        return field;
    }

    /**
     * Checks if {@code field} was already added to a struct. Offsets accumulate in
     * {@link #bindToRoot}, so adding a field to a second struct would corrupt its offset.
     */
    private static boolean isNested(StructField field) {
        if (field instanceof Field) {
            return ((Field<?>)field).root != null;
        }
        if (field instanceof Struct) {
            return !((Struct)field).isRoot();
        }
        return false;
    }

    /**
     * Returns the fields.
     *
     * @return unmodifiable list of fields
     */
    public List<StructField> getFields() {
        return Collections.unmodifiableList(fields);
    }

    /**
     * Returns the fields of a type.
     *
     * @param <T> field type
     * @param type field class
     * @return unmodifiable list of matching fields
     */
    @SuppressWarnings("unchecked")
    public <T extends StructField> List<T> getFields(Class<T> type) {
        return fields.stream()
                .filter(f -> type.isAssignableFrom(f.getClass()))
                .map(f -> (T)f)
                .collect(Collectors.toUnmodifiableList());
    }

    /**
     * Gets the byte offset of {@code field} within one instance of this struct, relative to this
     * struct's own offset, even if this struct is nested in another.
     *
     * @param field field to find the offset of; compared by identity, not equality
     * @return byte offset of {@code field} within this struct
     * @throws IllegalArgumentException if {@code field} is not one of this struct's fields
     */
    public int getFieldOffset(StructField field) {
        for (StructField f : fields) {
            if (f == field) {
                // both offsets are relative to the root, and accumulated the same nesting above this struct
                return f.rootStructOffset() - rootOffset;
            }
        }
        throw new IllegalArgumentException(field + " is not a field of this struct.");
    }

    /**
     * A plain value member of a struct, such as a float, vector or matrix.
     *
     * <p>Unlike the deprecated {@link StructLayout} descriptions, a field decides its own
     * layout and serialization through the hooks {@link #alignment()}, {@link #size()},
     * {@link #write} and {@link #read}. Concrete field classes, such as those nested in
     * {@link Std140Struct}, {@link Std430Struct} and {@link OptimalStruct}, implement each hook for one
     * type in one layout, so {@link #set} and {@link #get} on such a field compile to a
     * monomorphic call the JIT can inline, instead of an interface call through a description
     * looked up by type.</p>
     *
     * <p>Fields read and write with absolute operations at {@link #offset()}. Because the bound
     * buffer's cache is shared, and other bindings narrow its limit, a field widens the limit to
     * the cache's capacity before reading it through a {@code ByteBuffer}. The position is never
     * moved.</p>
     *
     * <p>The field classes of each layout write a direct, native-order cache straight to its
     * {@link DataBuffer#getBaseAddress() address}, with unchecked stores whose range is only
     * checked by assertions, and other caches through their {@code ByteBuffer}. Writing through
     * the {@code ByteBuffer} is a virtual call per value, which the JIT only inlines while each
     * call site sees few buffer classes, and a store of raw memory makes it reload the buffer's
     * bounds before each following one.</p>
     *
     * @param <T> value type
     */
    public static abstract class Field <T> implements ValueField<T> {

        /** Root struct the field belongs to, or null. */
        protected Struct root;
        private int rootOffset;
        private T alias;

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        protected Field(T alias) {
            assert alias != null : "Alias cannot be null.";
            this.alias = alias;
        }

        @Override
        public void bindToRoot(Struct root, int offset) {
            this.root = root;
            this.rootOffset += offset;
        }

        @Override
        public int rootStructOffset() {
            return rootOffset;
        }

        /**
         * Writes {@code value} to {@code buffer} at the absolute byte {@code position}.
         * The limit of {@code buffer} is its capacity, but its position is whatever was left by
         * the last thing bound to the buffer, so implementations should not depend on it.
         *
         * @param buffer buffer to write to
         * @param position absolute byte position of this field in {@code buffer}
         * @param value value to write
         */
        protected abstract void write(DataBuffer buffer, int position, T value);

        /**
         * Reads a value from {@code buffer} at the absolute byte {@code position}.
         * The limit of {@code buffer} is its capacity, but its position is whatever was left by
         * the last thing bound to the buffer, so implementations should not depend on it.
         *
         * @param buffer buffer to read from
         * @param position absolute byte position of this field in {@code buffer}
         * @param store object to read into, if the type is mutable (may be null)
         * @return the value read, {@code store} if it was used
         */
        protected abstract T read(DataBuffer buffer, int position, T store);

        @Override
        public void bind(GpuBuffer buffer, int offset) {
            throw new UnsupportedOperationException("Fields must be bound with a struct.");
        }

        @Override
        public void unbind() {
            throw new UnsupportedOperationException("Fields must be unbound with a struct.");
        }

        /**
         * Gets the bound buffer's cache, with its limit widened to its capacity, for reading and
         * writing this field with absolute operations at {@link #offset()}. Absolute operations
         * are checked against the limit, which other bindings of the shared cache narrow.
         *
         * @return cache of the bound buffer
         */
        protected final DataBuffer data() {
            DataBuffer data = root.getBuffer().cache();
            ByteBuffer bytes = data.getBytes();
            bytes.limit(bytes.capacity());
            return data;
        }

        /**
         * Gets the bound buffer's cache for writing this field at {@link #offset()}. Unlike
         * {@link #data()}, its limit is left as it is: writers either store to its address,
         * which ignores the limit, or widen the limit themselves.
         *
         * @return cache of the bound buffer
         */
        protected final DataBuffer target() {
            return root.getBuffer().cache();
        }

        /**
         * Describes a write of {@code size} bytes at {@code position} that does not fit in
         * {@code buffer}, for the message of a failed bounds assertion.
         *
         * @param position byte position of the write
         * @param size number of bytes written
         * @param buffer buffer written to
         * @return message of the failed assertion
         */
        protected static String outOfBounds(int position, int size, DataBuffer buffer) {
            return "Write of " + size + " bytes at " + position + " is out of bounds for capacity "
                    + buffer.capacity() + ".";
        }

        /**
         * Gets the bound buffer's bytes, for reading this field with absolute operations at
         * {@link #offset()}.
         *
         * @return bytes of the bound buffer's cache
         */
        protected final ByteBuffer readBytes() {
            return data().getBytes();
        }

        @Override
        public DataBuffer cache() {
            return root.getBuffer().cache().region(offset(), size());
        }

        @Override
        public GpuBuffer getBuffer() {
            return root.getBuffer();
        }

        @Override
        public final int offset() {
            return root.offset() + rootOffset;
        }

        @Override
        public final void set(T value) {
            write(data(), root.offset() + rootOffset, value);
        }

        @Override
        public final T get(T store) {
            return read(data(), root.offset() + rootOffset, store);
        }

        @Override
        public final T get() {
            return alias = read(data(), root.offset() + rootOffset, alias);
        }

    }

}
