package com.jme3.vulkan.mesh;

import com.jme3.math.*;
import com.jme3.util.struct.ValueField;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.formats.Format;

import java.util.HashMap;
import java.util.Map;

/**
 * A named attribute within a vertex {@link com.jme3.util.struct.Struct}, such as
 * {@link CommonAttributes#position}, describing both how
 * it is read and written on the host (via {@link #get()}/{@link #set}, like
 * {@link com.jme3.util.struct.Struct.Field}) and the device vertex format(s) it occupies
 * (via {@link #getFormats()}).
 *
 * @param <T> value type of this attribute
 */
public class VertexAttr <T> implements ValueField<T> {

    public static final Map<Class, Format[]> implicitFormats = new HashMap<>();

    public static void addImplicitFormat(Class type, Format... formats) {
        if (formats.length == 0) {
            throw new IllegalArgumentException("At least one format must be specified.");
        }
        implicitFormats.put(type, formats);
    }

    static {
        // booleans are written as 4-byte integers by every StructLayout
        addImplicitFormat(Boolean.class, Format.R32_UInt);
        addImplicitFormat(Integer.class, Format.R32_SInt);
        addImplicitFormat(Float.class, Format.R32_SFloat);
        addImplicitFormat(Vector2f.class, Format.RG32_SFloat);
        addImplicitFormat(Vector3f.class, Format.RGB32_SFloat);
        addImplicitFormat(Vector4f.class, Format.RGBA32_SFloat);
        addImplicitFormat(Vector2i.class, Format.RG32_SInt);
        addImplicitFormat(Vector3i.class, Format.RGB32_SInt);
        addImplicitFormat(Vector4i.class, Format.RGBA32_SInt);
        addImplicitFormat(ColorRGBA.class, Format.RGBA32_SFloat);
        addImplicitFormat(ColorRGBA8.class, Format.RGBA8_UNorm);
        addImplicitFormat(Matrix3f.class, Format.RGB32_SFloat, Format.RGB32_SFloat, Format.RGB32_SFloat);
        addImplicitFormat(Matrix4f.class, Format.RGBA32_SFloat, Format.RGBA32_SFloat, Format.RGBA32_SFloat, Format.RGBA32_SFloat);
    }

    private final String name;
    private final Format[] formats;
    private final ValueField<T> field;

    public VertexAttr(String name, ValueField<T> field, Class<T> type) {
        this.field = field;
        assert name != null : "Attribute name cannot be null.";
        this.name = name;
        this.formats = implicitFormats.get(type);
        assert formats != null : type + " has no implicit formats assigned to it. " +
                "Specify formats manually or register implicit formats";
    }

    public VertexAttr(String name, ValueField<T> field, Format... formats) {
        this.field = field;
        assert name != null : "Name cannot be null.";
        assert formats != null && formats.length != 0 : "At least one format must be specified.";
        this.name = name;
        this.formats = formats;
    }

    @Override
    public void bind(GpuBuffer buffer, int offset) {
        field.bind(buffer, offset);
    }

    @Override
    public void unbind() {
        field.unbind();
    }

    @Override
    public DataBuffer cache() {
        return field.cache();
    }

    @Override
    public GpuBuffer getBuffer() {
        return field.getBuffer();
    }

    @Override
    public int offset() {
        return field.offset();
    }

    @Override
    public int alignment() {
        return field.alignment();
    }

    @Override
    public int size() {
        return field.size();
    }

    /**
     * Writes {@code value} into this attribute's bound location.
     *
     * @param value value to write
     */
    @Override
    public void set(T value) {
        field.set(value);
    }

    /**
     * Reads this attribute's bound location into {@code store}.
     *
     * @param store object to read into
     * @return {@code store}
     */
    @Override
    public T get(T store) {
        return field.get(store);
    }

    /**
     * Reads this attribute's bound location into this attribute's own alias, the same
     * object given at construction, and returns it.
     *
     * @return this attribute's alias, updated in place
     */
    @Override
    public T get() {
        return field.get();
    }

    /**
     * Gets this attribute's name, e.g. one of
     * {@link CommonAttributes}.
     *
     * @return attribute name
     */
    public String getName() {
        return name;
    }

    public Format[] getFormats() {
        return formats;
    }

}
