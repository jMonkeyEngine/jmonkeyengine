package com.jme3.util.struct;

import com.jme3.math.*;
import com.jme3.buffer.DataBuffer;

import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Layout rules of structs: alignment and size of structs, array elements and field types.
 *
 * @deprecated superseded by {@link Std140Struct}, {@link Std430Struct} and {@link OptimalStruct}
 */
@Deprecated
public abstract class StructLayout {

    /**
     * Names of the built-in layouts.
     *
     * @deprecated superseded by the struct classes
     */
    @Deprecated
    public enum Type {

        /** GLSL std140 layout. */
        std140,
        /** GLSL std430 layout. */
        std430,
        /** Tightly packed layout. */
        optimal

    }
    
    private static final Logger logger = Logger.getLogger(StructLayout.class.getName());
    
    private static final int VEC2_WIDTH = Float.BYTES * 2;
    private static final int VEC3_WIDTH = Float.BYTES * 3;
    private static final int VEC4_WIDTH = Float.BYTES * 4;

    // declared before the layouts below, whose constructors register them here
    private static final Map<String, StructLayout> layouts = new HashMap<>();

    /** GLSL std140 layout. */
    public static final StructLayout std140 = new StructLayout("std140") {
        @Override
        public int getStructAlignment(int minAlignment) {
            return FastMath.toMultipleOfPow2(minAlignment, VEC4_WIDTH);
        }
        @Override
        public int getStructSize(int alignment, int minSize) {
            return FastMath.toMultipleOfPow2(minSize, VEC4_WIDTH);
        }
        @Override
        public int getArrayElementAlignment(int minAlignment) {
            return FastMath.toMultipleOfPow2(minAlignment, VEC4_WIDTH);
        }
        @Override
        public int getArrayElementSize(int elementAlignment, int minSize) {
            return FastMath.toMultipleOfPow2(minSize, VEC4_WIDTH);
        }
    };
    /** GLSL std430 layout. */
    public static final StructLayout std430 = new StructLayout("std430") {
        @Override
        public int getStructAlignment(int minAlignment) {
            return minAlignment;
        }
        @Override
        public int getStructSize(int alignment, int minSize) {
            return FastMath.toMultipleOfPow2(minSize, alignment);
        }
        @Override
        public int getArrayElementAlignment(int minAlignment) {
            return minAlignment;
        }
        @Override
        public int getArrayElementSize(int elementAlignment, int minSize) {
            return FastMath.toMultipleOfPow2(minSize, elementAlignment);
        }
    };
    /** Tightly packed layout. */
    public static final StructLayout optimal = new StructLayout("optimal") {
        @Override
        public int getStructAlignment(int minAlignment) {
            return minAlignment;
        }
        @Override
        public int getStructSize(int alignment, int minSize) {
            return minSize;
        }
        @Override
        public int getArrayElementAlignment(int minAlignment) {
            return minAlignment;
        }
        @Override
        public int getArrayElementSize(int elementAlignment, int minSize) {
            return minSize;
        }
    };


    private static void addToAllLayouts(FieldDescription desc, Class... types) {
        std140.addFieldDescription(desc, types);
        std430.addFieldDescription(desc, types);
        optimal.addFieldDescription(desc, types);
    }

    private static void addToLayouts(FieldDescription desc, StructLayout[] layouts, Class... types) {
        for (StructLayout l : layouts) {
            l.addFieldDescription(desc, types);
        }
    }
    
    /**
     * Finds a layout by identifier.
     *
     * @param identifier layout identifier
     * @return layout, or null
     */
    public static StructLayout getLayoutByIdentifier(String identifier) {
        return layouts.get(identifier);
    }

    static {
        
        final StructLayout[] stds = {std140, std430};

        // general descriptions
        addToAllLayouts(new ObjectDesc<Boolean>(Float.BYTES, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Boolean value) {
                buffer.putInt(value ? Integer.MAX_VALUE : 0);
            }
            @Override
            public Boolean read(DataBuffer buffer, Boolean store) {
                return buffer.getInt() != 0;
            }
        }, boolean.class, Boolean.class);
        addToAllLayouts(new ObjectDesc<Integer>(Float.BYTES, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Integer value) {
                buffer.putInt(value);
            }
            @Override
            public Integer read(DataBuffer buffer, Integer store) {
                return buffer.getInt();
            }
        }, int.class, Integer.class);
        addToAllLayouts(new ObjectDesc<Float>(Float.BYTES, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Float value) {
                buffer.putFloat(value);
            }
            @Override
            public Float read(DataBuffer buffer, Float store) {
                return buffer.getFloat();
            }
        }, float.class, Float.class);
        addToLayouts(new ObjectDesc<Long>(VEC2_WIDTH, VEC2_WIDTH) {
            @Override
            public void write(DataBuffer buffer, Long value) {
                buffer.putLong(value);
            }
            @Override
            public Long read(DataBuffer buffer, Long store) {
                return buffer.getLong();
            }
        }, stds, long.class, Long.class);
        addToLayouts(new ObjectDesc<Vector2f>(VEC2_WIDTH, VEC2_WIDTH) {
            @Override
            public void write(DataBuffer buffer, Vector2f value) {
                buffer.put(value);
            }
            @Override
            public Vector2f read(DataBuffer buffer, Vector2f store) {
                return buffer.get(store);
            }
        }, stds, Vector2f.class);
        addToLayouts(new ObjectDesc<Vector3f>(Float.BYTES * 3, VEC4_WIDTH) {
            @Override
            public void write(DataBuffer buffer, Vector3f value) {
                buffer.put(value);
            }
            @Override
            public Vector3f read(DataBuffer buffer, Vector3f store) {
                return buffer.get(store);
            }
        }, stds, Vector3f.class);
        addToLayouts(new ObjectDesc<Vector4f>(VEC4_WIDTH, VEC4_WIDTH) {
            @Override
            public void write(DataBuffer buffer, Vector4f value) {
                buffer.put(value);
            }
            @Override
            public Vector4f read(DataBuffer buffer, Vector4f store) {
                return buffer.get(store);
            }
        }, stds, Vector4f.class);
        addToLayouts(new ObjectDesc<ColorRGBA>(VEC4_WIDTH, VEC4_WIDTH) {
            @Override
            public void write(DataBuffer buffer, ColorRGBA value) {
                buffer.put(value);
            }
            @Override
            public ColorRGBA read(DataBuffer buffer, ColorRGBA store) {
                return buffer.get(store);
            }
        }, stds, ColorRGBA.class);
        addToLayouts(new ObjectDesc<Matrix3f>(Float.BYTES * 12, VEC4_WIDTH) {
            @Override
            public void write(DataBuffer buffer, Matrix3f value) {
                buffer.putStd(value);
            }
            @Override
            public Matrix3f read(DataBuffer buffer, Matrix3f store) {
                return buffer.getStd(store);
            }
        }, stds, Matrix3f.class);
        addToLayouts(new ObjectDesc<Matrix4f>(Float.BYTES << 4, VEC4_WIDTH) {
            @Override
            public void write(DataBuffer buffer, Matrix4f value) {
                buffer.put(value);
            }
            @Override
            public Matrix4f read(DataBuffer buffer, Matrix4f store) {
                return buffer.get(store);
            }
        }, stds, Matrix4f.class);

        // 8-bit colors are four consecutive bytes, read as a 4-byte scalar by std140 and std430
        std140.addFieldDescription(new Color8Desc(Integer.BYTES), ColorRGBA8.class);
        std430.addFieldDescription(new Color8Desc(Integer.BYTES), ColorRGBA8.class);

        // integer vectors align like their float equivalents
        addToLayouts(new Vec2iDesc(VEC2_WIDTH), stds, Vector2i.class);
        addToLayouts(new Vec3iDesc(VEC4_WIDTH), stds, Vector3i.class);
        addToLayouts(new Vec4iDesc(VEC4_WIDTH), stds, Vector4i.class);

        // packed descriptions
        optimal.addFieldDescription(new Color8Desc(Byte.BYTES), ColorRGBA8.class);
        optimal.addFieldDescription(new Vec2iDesc(Integer.BYTES), Vector2i.class);
        optimal.addFieldDescription(new Vec3iDesc(Integer.BYTES), Vector3i.class);
        optimal.addFieldDescription(new Vec4iDesc(Integer.BYTES), Vector4i.class);
        optimal.addFieldDescription(new ObjectDesc<Long>(VEC2_WIDTH, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Long value) {
                buffer.putLong(value);
            }
            @Override
            public Long read(DataBuffer buffer, Long store) {
                return buffer.getLong();
            }
        }, long.class, Long.class);
        optimal.addFieldDescription(new ObjectDesc<Vector2f>(VEC2_WIDTH, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Vector2f value) {
                buffer.put(value);
            }
            @Override
            public Vector2f read(DataBuffer buffer, Vector2f store) {
                return buffer.get(store);
            }
        }, Vector2f.class);
        optimal.addFieldDescription(new ObjectDesc<Vector3f>(VEC3_WIDTH, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Vector3f value) {
                buffer.put(value);
            }
            @Override
            public Vector3f read(DataBuffer buffer, Vector3f store) {
                return buffer.get(store);
            }
        }, Vector3f.class);
        optimal.addFieldDescription(new ObjectDesc<Vector4f>(VEC4_WIDTH, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Vector4f value) {
                buffer.put(value);
            }
            @Override
            public Vector4f read(DataBuffer buffer, Vector4f store) {
                return buffer.get(store);
            }
        }, Vector4f.class);
        optimal.addFieldDescription(new ObjectDesc<ColorRGBA>(VEC4_WIDTH, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, ColorRGBA value) {
                buffer.put(value);
            }
            @Override
            public ColorRGBA read(DataBuffer buffer, ColorRGBA store) {
                return buffer.get(store);
            }
        }, ColorRGBA.class);
        optimal.addFieldDescription(new ObjectDesc<Matrix3f>(VEC3_WIDTH * 3, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Matrix3f value) {
                buffer.putStd(value);
            }
            @Override
            public Matrix3f read(DataBuffer buffer, Matrix3f store) {
                return buffer.getStd(store);
            }
        }, Matrix3f.class);
        optimal.addFieldDescription(new ObjectDesc<Matrix4f>(Float.BYTES << 4, Float.BYTES) {
            @Override
            public void write(DataBuffer buffer, Matrix4f value) {
                buffer.put(value);
            }
            @Override
            public Matrix4f read(DataBuffer buffer, Matrix4f store) {
                return buffer.get(store);
            }
        }, Matrix4f.class);

    }
    
    private final String identifier;
    private final Map<Class, FieldDescription> fields = new HashMap<>();

    /**
     * Creates and registers a layout.
     *
     * @param identifier layout identifier
     */
    public StructLayout(String identifier) {
        this.identifier = identifier;
        if (layouts.put(identifier, this) != null) {
            logger.log(Level.WARNING, "Overwriting layout \"{0}\" can result in incoherent data.", identifier);
        }
    }
    
    /**
     * Returns the identifier.
     *
     * @return identifier
     */
    public String getIdentifier() {
        return identifier;
    }

    /**
     * Adds the description of field types.
     *
     * @param desc field description
     * @param types classes described
     * @throws IllegalArgumentException if a class is already described
     */
    public void addFieldDescription(FieldDescription desc, Class... types) {
        for (Class t : types) {
            if (fields.putIfAbsent(t, desc) != null) {
                throw new IllegalArgumentException(t + " is already described.");
            }
        }
    }

    /**
     * Returns the alignment of a struct.
     *
     * @param minAlignment largest alignment of its fields
     * @return struct alignment
     */
    public abstract int getStructAlignment(int minAlignment);

    /**
     * Returns the size of a struct.
     *
     * @param alignment struct alignment
     * @param minSize size of its fields
     * @return struct size
     */
    public abstract int getStructSize(int alignment, int minSize);

    /**
     * Returns the alignment of array elements.
     *
     * @param minAlignment alignment of the element type
     * @return element alignment
     */
    public abstract int getArrayElementAlignment(int minAlignment);

    /**
     * Returns the size of array elements.
     *
     * @param elementAlignment element alignment
     * @param minSize size of the element type
     * @return element size
     */
    public abstract int getArrayElementSize(int elementAlignment, int minSize);

    /**
     * Returns the description of a field type.
     *
     * @param <T> value type
     * @param type field class
     * @return field description, or null
     */
    @SuppressWarnings("unchecked")
    public <T> FieldDescription<T> getFieldDescription(Class type) {
        return fields.get(type);
    }

    /**
     * Describes a {@link ColorRGBA8} as its red, green, blue, and alpha bytes in that order.
     */
    private static class Color8Desc extends ObjectDesc<ColorRGBA8> {

        private Color8Desc(int alignment) {
            super(Integer.BYTES, alignment);
        }

        @Override
        public void write(DataBuffer buffer, ColorRGBA8 value) {
            buffer.putByte((byte)value.getRed()).putByte((byte)value.getGreen())
                  .putByte((byte)value.getBlue()).putByte((byte)value.getAlpha());
        }

        @Override
        public ColorRGBA8 read(DataBuffer buffer, ColorRGBA8 store) {
            if (store == null) {
                store = new ColorRGBA8();
            }
            return store.set(buffer.getByte(), buffer.getByte(), buffer.getByte(), buffer.getByte());
        }

    }

    /**
     * Describes a {@link Vector2i} as its x and y components in that order.
     */
    private static class Vec2iDesc extends ObjectDesc<Vector2i> {

        private Vec2iDesc(int alignment) {
            super(Integer.BYTES * 2, alignment);
        }

        @Override
        public void write(DataBuffer buffer, Vector2i value) {
            buffer.putInt(value.x).putInt(value.y);
        }

        @Override
        public Vector2i read(DataBuffer buffer, Vector2i store) {
            if (store == null) {
                store = new Vector2i();
            }
            return store.set(buffer.getInt(), buffer.getInt());
        }

    }

    /**
     * Describes a {@link Vector3i} as its x, y, and z components in that order.
     */
    private static class Vec3iDesc extends ObjectDesc<Vector3i> {

        private Vec3iDesc(int alignment) {
            super(Integer.BYTES * 3, alignment);
        }

        @Override
        public void write(DataBuffer buffer, Vector3i value) {
            buffer.putInt(value.x).putInt(value.y).putInt(value.z);
        }

        @Override
        public Vector3i read(DataBuffer buffer, Vector3i store) {
            if (store == null) {
                store = new Vector3i();
            }
            return store.set(buffer.getInt(), buffer.getInt(), buffer.getInt());
        }

    }

    /**
     * Describes a {@link Vector4i} as its x, y, z, and w components in that order.
     */
    private static class Vec4iDesc extends ObjectDesc<Vector4i> {

        private Vec4iDesc(int alignment) {
            super(Integer.BYTES * 4, alignment);
        }

        @Override
        public void write(DataBuffer buffer, Vector4i value) {
            buffer.putInt(value.x).putInt(value.y).putInt(value.z).putInt(value.w);
        }

        @Override
        public Vector4i read(DataBuffer buffer, Vector4i store) {
            if (store == null) {
                store = new Vector4i();
            }
            return store.set(buffer.getInt(), buffer.getInt(), buffer.getInt(), buffer.getInt());
        }

    }

    /**
     * Description of an object field type with a fixed size and alignment.
     *
     * @param <T> value type
     */
    public static abstract class ObjectDesc <T> implements FieldDescription<T> {

        private final int size, alignment;

        /**
         * Creates an object desc.
         *
         * @param size size in bytes
         * @param alignment alignment in bytes
         */
        public ObjectDesc(int size, int alignment) {
            this.size = size;
            this.alignment = alignment;
        }

        @Override
        public int getSize() {
            return size;
        }

        @Override
        public int getAlignment() {
            return alignment;
        }

    }

}
