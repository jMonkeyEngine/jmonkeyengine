package com.jme3.util.struct;

import com.jme3.vulkan.buffer.DataBuffer;

/**
 * A {@link Struct.Field} whose layout and serialization are looked up by the type of its alias
 * in the {@link StructLayout} passed to {@link #setupLayout}, as every {@code Struct.Field}
 * did before fields decided their own layout.
 *
 * <p>Every read and write goes through a {@link FieldDescription} interface call, which the JIT
 * often cannot inline. Use the fields nested in {@link Struct140}, {@link Struct430} or
 * {@link StructOptimal} instead where the layout is known.</p>
 *
 * @param <T> value type
 * @deprecated {@link StructLayout} is deprecated
 */
@Deprecated
public class LayoutField <T> extends Struct.Field<T> {

    private final Class<?> type;
    private FieldDescription<T> desc;

    public LayoutField(T alias) {
        super(alias);
        this.type = alias.getClass();
    }

    @Override
    public void setupLayout(StructLayout layout) {
        desc = layout.getFieldDescription(type);
    }

    @Override
    public int alignment() {
        return desc.getAlignment();
    }

    @Override
    public int size() {
        return desc.getSize();
    }

    @Override
    protected void write(DataBuffer buffer, int position, T value) {
        desc.write(buffer.region(position, desc.getSize()), value);
    }

    @Override
    protected T read(DataBuffer buffer, int position, T store) {
        return desc.read(buffer.region(position, desc.getSize()), store);
    }

}
