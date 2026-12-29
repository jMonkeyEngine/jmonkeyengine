package com.jme3.mesh;

import com.jme3.math.*;
import com.jme3.util.struct.FieldKind;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructField;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.formats.Format;

import java.util.HashMap;
import java.util.Map;

/**
 * A named attribute within a vertex {@link com.jme3.util.struct.Struct}, such as
 * {@link CommonAttributes#position}, carrying the {@link StructField} that reads and writes it on
 * the host, {@link #getField() got} as its own type, and describing the device vertex format(s) it
 * occupies (via {@link #getFormats()}). The attribute is the member of the struct; it lays out and
 * binds the field it carries in its place. Values are read and written through the field, e.g.
 * {@code vertex.position.getField().set(v)}, so those calls are made on the field's declared type.
 *
 * @param <F> type of the field carried
 */
public class VertexAttr <F extends StructField> implements StructField {

    /** Default formats of each field type, used when an attribute is created without formats. */
    public static final Map<Class, Format[]> implicitFormats = new HashMap<>();

    /**
     * Registers the default formats of a field type.
     *
     * @param type field class
     * @param formats formats, at least one
     * @throws IllegalArgumentException if no formats are given
     */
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
    private final F field;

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
    public VertexAttr(String name, F field) {
        this(name, field, implicitFormats(field));
    }

    /**
     * Creates an attribute whose formats are the {@link #addImplicitFormat implicit formats} of
     * {@code type}.
     *
     * @param name attribute name (not null)
     * @param field field reading and writing the attribute's value
     * @param type value type of {@code field}, as registered with {@link #addImplicitFormat}
     */
    public VertexAttr(String name, F field, Class<?> type) {
        this.field = field;
        assert name != null : "Attribute name cannot be null.";
        this.name = name;
        this.formats = implicitFormats.get(type);
        assert formats != null : type + " has no implicit formats assigned to it. " +
                "Specify formats manually or register implicit formats";
    }

    /**
     * Creates an attribute with explicit formats.
     *
     * @param name attribute name
     * @param field field carried
     * @param formats formats, at least one
     */
    public VertexAttr(String name, F field, Format... formats) {
        this.field = field;
        assert name != null : "Name cannot be null.";
        assert formats != null && formats.length != 0 : "At least one format must be specified.";
        this.name = name;
        this.formats = formats;
    }

    private static Format[] implicitFormats(StructField field) {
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

    private static Class<?> valueType(StructField f) {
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
     * Gets the field carried, which reads and writes this attribute's value wherever this
     * attribute is bound.
     *
     * @return field carried
     */
    public F getField() {
        return field;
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

    /**
     * Returns the formats.
     *
     * @return formats
     */
    public Format[] getFormats() {
        return formats;
    }

}
