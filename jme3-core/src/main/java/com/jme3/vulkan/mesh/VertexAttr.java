package com.jme3.vulkan.mesh;

import com.jme3.math.*;
import com.jme3.util.struct.FieldKind;
import com.jme3.util.struct.Struct;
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

    /// Performance Note:
    /// The generic representing the value type may cause field call sites to
    /// become megamorphic. If this is a problem, the fix is to have T be the
    /// delegated StructField type.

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

    /**
     * Creates an attribute whose formats are the {@link #addImplicitFormat implicit formats} of
     * the value type of {@code field}, as told by the {@link FieldKind} it implements.
     *
     * @param name attribute name (not null)
     * @param field field reading and writing the attribute's value; must implement a
     *              {@link FieldKind}, as the fields of each layout struct do
     * @throws IllegalArgumentException if {@code field} implements no {@link FieldKind}, or its
     *                                  value type has no implicit formats
     */
    public VertexAttr(String name, ValueField<T> field) {
        this(name, field, implicitFormats(field));
    }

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

    private static Format[] implicitFormats(ValueField<?> field) {
        Class<?> type = valueType(field);
        if (type == null) {
            throw new IllegalArgumentException(field.getClass().getName() + " implements no FieldKind, "
                    + "so its value type is unknown. Specify the type or formats explicitly.");
        }
        Format[] formats = implicitFormats.get(type);
        if (formats == null) {
            throw new IllegalArgumentException(type.getName() + " has no implicit formats assigned to it. "
                    + "Specify formats manually or register implicit formats.");
        }
        return formats;
    }

    private static Class<?> valueType(ValueField<?> f) {
        if (f instanceof FieldKind.Float) return Float.class;
        if (f instanceof FieldKind.Vec2) return Vector2f.class;
        if (f instanceof FieldKind.Vec3) return Vector3f.class;
        if (f instanceof FieldKind.Vec4) return Vector4f.class;
        if (f instanceof FieldKind.Color) return ColorRGBA.class;
        if (f instanceof FieldKind.Color8) return ColorRGBA8.class;
        if (f instanceof FieldKind.Int) return Integer.class;
        if (f instanceof FieldKind.Vec2i) return Vector2i.class;
        if (f instanceof FieldKind.Vec3i) return Vector3i.class;
        if (f instanceof FieldKind.Vec4i) return Vector4i.class;
        if (f instanceof FieldKind.Bool) return Boolean.class;
        if (f instanceof FieldKind.Long) return Long.class;
        if (f instanceof FieldKind.Mat3) return Matrix3f.class;
        if (f instanceof FieldKind.Mat4) return Matrix4f.class;
        return null;
    }

    @Override
    public void bindToRoot(Struct root, int offset) {
        field.bindToRoot(root, offset);
    }

    @Override
    public int rootStructOffset() {
        return field.rootStructOffset();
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
