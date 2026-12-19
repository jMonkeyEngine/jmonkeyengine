package com.jme3.util.struct;

import com.jme3.math.FastMath;
import com.jme3.vulkan.buffer.BufferBindingInfo;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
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

    private final List<StructField> fields = new LinkedList<>();
    private final BufferBindingInfo binding = new BufferBindingInfo();
    private int alignment, size;

    protected final void setupLayout() {
        alignment = size = 0;
        for (StructField f : fields) {
            alignment = Math.max(alignment, f.alignment());
            size = FastMath.alignToPowerOfTwo(size, f.alignment()) + f.size();
        }
        alignment = getStructAlignment(alignment);
        size = getStructSize(alignment, size);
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
        binding.setBuffer(buffer);
        binding.setOffset(offset);
        binding.setLimit(offset + size);
        for (StructField f : fields) {
            f.bind(buffer, offset = FastMath.alignToPowerOfTwo(offset, f.alignment()));
            offset += f.size();
        }
    }

    @Override
    public void unbind() {
        binding.unbind();
        for (StructField f : fields) {
            f.unbind();
        }
    }

    @Override
    public DataBuffer cache() {
        return binding.cache();
    }

    @Override
    public GpuBuffer getBuffer() {
        return binding.getBuffer();
    }

    @Override
    public int offset() {
        return binding.getOffset();
    }

    @Override
    public int alignment() {
        return alignment;
    }

    @Override
    public int size() {
        return size;
    }

    protected final void add(StructField... fields) {
        if (binding.isBound()) {
            throw new IllegalStateException("Unable to add fields while bound.");
        }
        this.fields.addAll(Arrays.asList(fields));
    }

    protected final <F extends StructField> F add(F field) {
        if (binding.isBound()) {
            throw new IllegalStateException("Unable to add fields while bound.");
        }
        fields.add(field);
        return field;
    }

    public List<StructField> getFields() {
        return Collections.unmodifiableList(fields);
    }

    @SuppressWarnings("unchecked")
    public <T extends StructField> List<T> getFields(Class<T> type) {
        return fields.stream()
                .filter(f -> type.isAssignableFrom(f.getClass()))
                .map(f -> (T)f)
                .collect(Collectors.toUnmodifiableList());
    }

    /**
     * Gets the byte offset of {@code field} within one instance of this struct, i.e. the
     * same offset {@link #bind} would pass to {@code field}'s own {@code bind} call
     * relative to this struct's own offset. Recomputed from {@link #getFields()} on every
     * call rather than cached, since a struct's field count is small and this is only
     * expected to be queried at layout-setup time, not per element or per frame.
     *
     * @param field field to find the offset of; compared by identity, not equality
     * @return byte offset of {@code field} within this struct
     * @throws IllegalArgumentException if {@code field} is not one of this struct's fields
     */
    public int getFieldOffset(StructField field) {
        int offset = 0;
        for (StructField f : fields) {
            offset = FastMath.toMultipleOfPow2(offset, f.alignment());
            if (f == field) {
                return offset;
            }
            offset += f.size();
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
     * the cache's capacity before handing the cache to a hook. The position is never moved.</p>
     *
     * @param <T> value type
     */
    public static abstract class Field <T> implements ValueField<T> {

        private GpuBuffer buffer;
        private int offset;
        private T alias;

        /**
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        protected Field(T alias) {
            assert alias != null : "Alias cannot be null.";
            this.alias = alias;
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
            this.buffer = buffer;
            this.offset = offset;
        }

        @Override
        public void unbind() {
            buffer = null;
        }

        /**
         * Gets the bound buffer's cache, with its limit widened to its capacity, for reading and
         * writing this field with absolute operations at {@link #offset()}. Absolute operations
         * are checked against the limit, which other bindings of the shared cache narrow.
         *
         * @return cache of the bound buffer
         */
        protected final DataBuffer data() {
            DataBuffer data = buffer.cache();
            ByteBuffer bytes = data.getBytes();
            bytes.limit(bytes.capacity());
            return data;
        }

        /**
         * Marks this field's whole region of the bound buffer as written and gets the bound
         * buffer's bytes, for writing this field with absolute operations at {@link #offset()}.
         * Lets a field write several values with only one call to the buffer's tracker.
         *
         * @return bytes of the bound buffer's cache
         */
        protected final ByteBuffer writeBytes() {
            DataBuffer data = data();
            data.getTracker().add(offset, size());
            return data.getBytes();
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
            return buffer.cache().region(offset, size());
        }

        @Override
        public GpuBuffer getBuffer() {
            return buffer;
        }

        @Override
        public final int offset() {
            return offset;
        }

        @Override
        public final void set(T value) {
            write(data(), offset, value);
        }

        @Override
        public final T get(T store) {
            return read(data(), offset, store);
        }

        @Override
        public final T get() {
            return alias = read(data(), offset, alias);
        }

    }

}
