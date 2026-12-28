package com.jme3.util.struct;

import com.jme3.math.*;
import com.jme3.buffer.DataBuffer;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * A {@link Struct} laid out by the GLSL {@code std140} rules, the layout of uniform blocks.
 * Members are declared with the nested field classes, for example
 * {@code final Vec3Field position = add(new Vec3Field());}.
 *
 * <p>Each field class has its size, alignment, reading and writing fixed at compile time, so
 * calls to {@link Field#set} and {@link Field#get} on a field held by its own type can be
 * inlined by the JIT. Each also reads and writes plain primitives, as arguments and as
 * primitive arrays at an offset, so data kept in arrays can be copied to the buffer without
 * going through math objects.</p>
 *
 * <p>Structs and their array elements are aligned to, and padded to, a multiple of 16 bytes.
 * Arrays of scalars and vectors should be avoided, since std140 pads each of their elements to
 * 16 bytes as well.</p>
 */
public class Std140Struct extends ShadeableStruct {

    private static final int VEC4 = 4 * Float.BYTES;

    /**
     * Creates a std140 struct.
     */
    public Std140Struct() {
        super("std140");
    }

    @Override
    protected int getStructAlignment(int minAlignment) {
        return FastMath.toMultipleOfPow2(minAlignment, VEC4);
    }

    @Override
    protected int getStructSize(int alignment, int minSize) {
        return FastMath.toMultipleOfPow2(minSize, VEC4);
    }

    /**
     * Field holding a {@code bool}, laid out by the std140 rules: a 4-byte integer, nonzero when
     * true.
     */
    public static class BoolField extends Field<Boolean> implements FieldKind.Bool {

        /** Size of the field, in bytes. */
        public static final int SIZE = Integer.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = Integer.BYTES;

        /**
         * Creates a field.
         */
        public BoolField() {
            this(false);
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public BoolField(Boolean alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, int v) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, v);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 4 : outOfBounds(p, 4, buffer);
            address += p;
            MemoryUtil.memPutInt(address, v);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, int v) {
            bytes.limit(bytes.capacity());
            bytes.putInt(p, v);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Boolean value) {
            put(buffer, position, value ? Integer.MAX_VALUE : 0);
        }

        @Override
        protected final Boolean read(DataBuffer buffer, int position, Boolean store) {
            return buffer.getInt(position) != 0;
        }

        /**
         * Writes the value.
         *
         * @param value value to write
         */
        public void set(boolean value) {
            put(target(), offset(), value ? Integer.MAX_VALUE : 0);
        }

        /**
         * Reads the value.
         *
         * @return value
         */
        public boolean getBoolean() {
            return data().getInt(offset()) != 0;
        }

        /**
         * Writes {@code src[srcOffset]}.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(boolean[] src, int srcOffset) {
            set(src[srcOffset]);
        }

        /**
         * Reads into {@code dst[dstOffset]}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public boolean[] get(boolean[] dst, int dstOffset) {
            dst[dstOffset] = getBoolean();
            return dst;
        }

    }

    /**
     * Field holding an {@code int}, laid out by the std140 rules.
     */
    public static class IntField extends Field<Integer> implements FieldKind.Int {

        /** Size of the field, in bytes. */
        public static final int SIZE = Integer.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = Integer.BYTES;

        /**
         * Creates a field.
         */
        public IntField() {
            this(0);
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public IntField(Integer alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, int v) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, v);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 4 : outOfBounds(p, 4, buffer);
            address += p;
            MemoryUtil.memPutInt(address, v);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, int v) {
            bytes.limit(bytes.capacity());
            bytes.putInt(p, v);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Integer value) {
            put(buffer, position, (int)value);
        }

        @Override
        protected final Integer read(DataBuffer buffer, int position, Integer store) {
            return buffer.getInt(position);
        }

        /**
         * Writes the value.
         *
         * @param value value to write
         */
        public void set(int value) {
            put(target(), offset(), (int)value);
        }

        /**
         * Reads the value.
         *
         * @return value
         */
        public int getInt() {
            return data().getInt(offset());
        }

        /**
         * Writes {@code src[srcOffset]}.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(int[] src, int srcOffset) {
            set(src[srcOffset]);
        }

        /**
         * Reads into {@code dst[dstOffset]}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public int[] get(int[] dst, int dstOffset) {
            dst[dstOffset] = getInt();
            return dst;
        }

    }

    /**
     * Field holding a {@code float}, laid out by the std140 rules.
     */
    public static class FloatField extends Field<Float> implements FieldKind.Float {

        /** Size of the field, in bytes. */
        public static final int SIZE = Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = Float.BYTES;

        /**
         * Creates a field.
         */
        public FloatField() {
            this(0f);
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public FloatField(Float alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float v) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, v);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 4 : outOfBounds(p, 4, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, v);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float v) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, v);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Float value) {
            put(buffer, position, (float)value);
        }

        @Override
        protected final Float read(DataBuffer buffer, int position, Float store) {
            return buffer.getFloat(position);
        }

        /**
         * Writes the value.
         *
         * @param value value to write
         */
        public void set(float value) {
            put(target(), offset(), (float)value);
        }

        /**
         * Reads the value.
         *
         * @return value
         */
        public float getFloat() {
            return data().getFloat(offset());
        }

        /**
         * Writes {@code src[srcOffset]}.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            set(src[srcOffset]);
        }

        /**
         * Reads into {@code dst[dstOffset]}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            dst[dstOffset] = getFloat();
            return dst;
        }

    }

    /**
     * Field holding a 64-bit integer, laid out by the std140 rules.
     */
    public static class LongField extends Field<Long> implements FieldKind.Long {

        /** Size of the field, in bytes. */
        public static final int SIZE = Long.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = Long.BYTES;

        /**
         * Creates a field.
         */
        public LongField() {
            this(0L);
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public LongField(Long alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, long v) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, v);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 8 : outOfBounds(p, 8, buffer);
            address += p;
            MemoryUtil.memPutLong(address, v);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, long v) {
            bytes.limit(bytes.capacity());
            bytes.putLong(p, v);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Long value) {
            put(buffer, position, (long)value);
        }

        @Override
        protected final Long read(DataBuffer buffer, int position, Long store) {
            return buffer.getLong(position);
        }

        /**
         * Writes the value.
         *
         * @param value value to write
         */
        public void set(long value) {
            put(target(), offset(), (long)value);
        }

        /**
         * Reads the value.
         *
         * @return value
         */
        public long getLong() {
            return data().getLong(offset());
        }

        /**
         * Writes {@code src[srcOffset]}.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(long[] src, int srcOffset) {
            set(src[srcOffset]);
        }

        /**
         * Reads into {@code dst[dstOffset]}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public long[] get(long[] dst, int dstOffset) {
            dst[dstOffset] = getLong();
            return dst;
        }

    }

    /**
     * Field holding a {@code vec2}, laid out by the std140 rules.
     */
    public static class Vec2Field extends Field<Vector2f> implements FieldKind.Vec2 {

        /** Size of the field, in bytes. */
        public static final int SIZE = 2 * Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 8;

        /**
         * Creates a field.
         */
        public Vec2Field() {
            this(new Vector2f());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Vec2Field(Vector2f alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float x, float y) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, x, y);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 8 : outOfBounds(p, 8, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, x);
            MemoryUtil.memPutFloat(address + 4, y);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float x, float y) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, x);
            bytes.putFloat(p + 4, y);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Vector2f value) {
            put(buffer, position, value.x, value.y);
        }

        @Override
        protected final Vector2f read(DataBuffer buffer, int position, Vector2f store) {
            if (store == null) {
                store = new Vector2f();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.x = bytes.getFloat(position);
            store.y = bytes.getFloat(position + 4);
            return store;
        }

        /**
         * Writes x and y.
         *
         * @param x x component
         * @param y y component
         */
        public void set(float x, float y) {
            put(target(), offset(), x, y);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 1]} as x and y.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1]);
        }

        /**
         * Reads into 2 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(float[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getFloat(p);
            dst[dstOffset + 1] = bytes.getFloat(p + 4);
            return dst;
        }

    }

    /**
     * Field holding a {@code vec3}, laid out by the std140 rules.
     */
    public static class Vec3Field extends Field<Vector3f> implements FieldKind.Vec3 {

        /** Size of the field, in bytes. */
        public static final int SIZE = 3 * Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public Vec3Field() {
            this(new Vector3f());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Vec3Field(Vector3f alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float x, float y, float z) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, x, y, z);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 12 : outOfBounds(p, 12, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, x);
            MemoryUtil.memPutFloat(address + 4, y);
            MemoryUtil.memPutFloat(address + 8, z);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float x, float y, float z) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, x);
            bytes.putFloat(p + 4, y);
            bytes.putFloat(p + 8, z);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Vector3f value) {
            put(buffer, position, value.x, value.y, value.z);
        }

        @Override
        protected final Vector3f read(DataBuffer buffer, int position, Vector3f store) {
            if (store == null) {
                store = new Vector3f();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.x = bytes.getFloat(position);
            store.y = bytes.getFloat(position + 4);
            store.z = bytes.getFloat(position + 8);
            return store;
        }

        /**
         * Writes x, y and z.
         *
         * @param x x component
         * @param y y component
         * @param z z component
         */
        public void set(float x, float y, float z) {
            put(target(), offset(), x, y, z);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 2]} as x, y and z.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2]);
        }

        /**
         * Reads into 3 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(float[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getFloat(p);
            dst[dstOffset + 1] = bytes.getFloat(p + 4);
            dst[dstOffset + 2] = bytes.getFloat(p + 8);
            return dst;
        }

    }

    /**
     * Field holding a {@code vec4}, laid out by the std140 rules.
     */
    public static class Vec4Field extends Field<Vector4f> implements FieldKind.Vec4 {

        /** Size of the field, in bytes. */
        public static final int SIZE = 4 * Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public Vec4Field() {
            this(new Vector4f());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Vec4Field(Vector4f alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float x, float y, float z, float w) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, x, y, z, w);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 16 : outOfBounds(p, 16, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, x);
            MemoryUtil.memPutFloat(address + 4, y);
            MemoryUtil.memPutFloat(address + 8, z);
            MemoryUtil.memPutFloat(address + 12, w);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float x, float y, float z, float w) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, x);
            bytes.putFloat(p + 4, y);
            bytes.putFloat(p + 8, z);
            bytes.putFloat(p + 12, w);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Vector4f value) {
            put(buffer, position, value.x, value.y, value.z, value.w);
        }

        @Override
        protected final Vector4f read(DataBuffer buffer, int position, Vector4f store) {
            if (store == null) {
                store = new Vector4f();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.x = bytes.getFloat(position);
            store.y = bytes.getFloat(position + 4);
            store.z = bytes.getFloat(position + 8);
            store.w = bytes.getFloat(position + 12);
            return store;
        }

        /**
         * Writes x, y, z and w.
         *
         * @param w w component
         * @param x x component
         * @param y y component
         * @param z z component
         */
        public void set(float x, float y, float z, float w) {
            put(target(), offset(), x, y, z, w);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 3]} as x, y, z and w.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2], src[srcOffset + 3]);
        }

        /**
         * Reads into 4 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(float[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getFloat(p);
            dst[dstOffset + 1] = bytes.getFloat(p + 4);
            dst[dstOffset + 2] = bytes.getFloat(p + 8);
            dst[dstOffset + 3] = bytes.getFloat(p + 12);
            return dst;
        }

    }

    /**
     * Field holding a {@code vec4} holding a {@link ColorRGBA}, laid out by the std140 rules.
     */
    public static class ColorField extends Field<ColorRGBA> implements FieldKind.Color {

        /** Size of the field, in bytes. */
        public static final int SIZE = 4 * Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public ColorField() {
            this(new ColorRGBA());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public ColorField(ColorRGBA alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float r, float g, float b, float a) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, r, g, b, a);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 16 : outOfBounds(p, 16, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, r);
            MemoryUtil.memPutFloat(address + 4, g);
            MemoryUtil.memPutFloat(address + 8, b);
            MemoryUtil.memPutFloat(address + 12, a);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float r, float g, float b, float a) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, r);
            bytes.putFloat(p + 4, g);
            bytes.putFloat(p + 8, b);
            bytes.putFloat(p + 12, a);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, ColorRGBA value) {
            put(buffer, position, value.r, value.g, value.b, value.a);
        }

        @Override
        protected final ColorRGBA read(DataBuffer buffer, int position, ColorRGBA store) {
            if (store == null) {
                store = new ColorRGBA();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.r = bytes.getFloat(position);
            store.g = bytes.getFloat(position + 4);
            store.b = bytes.getFloat(position + 8);
            store.a = bytes.getFloat(position + 12);
            return store;
        }

        /**
         * Writes red, green, blue and alpha.
         *
         * @param a alpha component
         * @param b blue component
         * @param g green component
         * @param r red component
         */
        public void set(float r, float g, float b, float a) {
            put(target(), offset(), r, g, b, a);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 3]} as red, green, blue and
         * alpha.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2], src[srcOffset + 3]);
        }

        /**
         * Reads into 4 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(float[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getFloat(p);
            dst[dstOffset + 1] = bytes.getFloat(p + 4);
            dst[dstOffset + 2] = bytes.getFloat(p + 8);
            dst[dstOffset + 3] = bytes.getFloat(p + 12);
            return dst;
        }

    }

    /**
     * Field holding a {@link ColorRGBA8}, laid out by the std140 rules: its red, green, blue and
     * alpha bytes, in that order.
     */
    public static class Color8Field extends Field<ColorRGBA8> implements FieldKind.Color8 {

        /** Size of the field, in bytes. */
        public static final int SIZE = 4 * Byte.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 4;

        /**
         * Creates a field.
         */
        public Color8Field() {
            this(new ColorRGBA8());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Color8Field(ColorRGBA8 alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, byte r, byte g, byte b, byte a) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, r, g, b, a);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 4 : outOfBounds(p, 4, buffer);
            address += p;
            MemoryUtil.memPutByte(address, r);
            MemoryUtil.memPutByte(address + 1, g);
            MemoryUtil.memPutByte(address + 2, b);
            MemoryUtil.memPutByte(address + 3, a);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, byte r, byte g, byte b, byte a) {
            bytes.limit(bytes.capacity());
            bytes.put(p, r);
            bytes.put(p + 1, g);
            bytes.put(p + 2, b);
            bytes.put(p + 3, a);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, ColorRGBA8 value) {
            put(buffer, position, (byte)value.getRed(), (byte)value.getGreen(), (byte)value.getBlue(),
                    (byte)value.getAlpha());
        }

        @Override
        protected final ColorRGBA8 read(DataBuffer buffer, int position, ColorRGBA8 store) {
            if (store == null) {
                store = new ColorRGBA8();
            }
            ByteBuffer bytes = buffer.getBytes();
            return store.set(bytes.get(position), bytes.get(position + 1), bytes.get(position + 2),
                    bytes.get(position + 3));
        }

        /**
         * Writes red, green, blue and alpha, each 0 to 255 as an unsigned byte.
         *
         * @param a alpha component
         * @param b blue component
         * @param g green component
         * @param r red component
         */
        public void set(byte r, byte g, byte b, byte a) {
            put(target(), offset(), r, g, b, a);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 3]} as red, green, blue and
         * alpha, each 0 to 255 as an unsigned byte.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(byte[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2], src[srcOffset + 3]);
        }

        /**
         * Reads into 4 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(byte[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public byte[] get(byte[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.get(p);
            dst[dstOffset + 1] = bytes.get(p + 1);
            dst[dstOffset + 2] = bytes.get(p + 2);
            dst[dstOffset + 3] = bytes.get(p + 3);
            return dst;
        }

    }

    /**
     * Field holding an {@code ivec2}, laid out by the std140 rules.
     */
    public static class Vec2iField extends Field<Vector2i> implements FieldKind.Vec2i {

        /** Size of the field, in bytes. */
        public static final int SIZE = 2 * Integer.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 8;

        /**
         * Creates a field.
         */
        public Vec2iField() {
            this(new Vector2i());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Vec2iField(Vector2i alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, int x, int y) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, x, y);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 8 : outOfBounds(p, 8, buffer);
            address += p;
            MemoryUtil.memPutInt(address, x);
            MemoryUtil.memPutInt(address + 4, y);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, int x, int y) {
            bytes.limit(bytes.capacity());
            bytes.putInt(p, x);
            bytes.putInt(p + 4, y);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Vector2i value) {
            put(buffer, position, value.x, value.y);
        }

        @Override
        protected final Vector2i read(DataBuffer buffer, int position, Vector2i store) {
            if (store == null) {
                store = new Vector2i();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.x = bytes.getInt(position);
            store.y = bytes.getInt(position + 4);
            return store;
        }

        /**
         * Writes x and y.
         *
         * @param x x component
         * @param y y component
         */
        public void set(int x, int y) {
            put(target(), offset(), x, y);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 1]} as x and y.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(int[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1]);
        }

        /**
         * Reads into 2 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(int[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public int[] get(int[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getInt(p);
            dst[dstOffset + 1] = bytes.getInt(p + 4);
            return dst;
        }

    }

    /**
     * Field holding an {@code ivec3}, laid out by the std140 rules.
     */
    public static class Vec3iField extends Field<Vector3i> implements FieldKind.Vec3i {

        /** Size of the field, in bytes. */
        public static final int SIZE = 3 * Integer.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public Vec3iField() {
            this(new Vector3i());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Vec3iField(Vector3i alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, int x, int y, int z) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, x, y, z);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 12 : outOfBounds(p, 12, buffer);
            address += p;
            MemoryUtil.memPutInt(address, x);
            MemoryUtil.memPutInt(address + 4, y);
            MemoryUtil.memPutInt(address + 8, z);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, int x, int y, int z) {
            bytes.limit(bytes.capacity());
            bytes.putInt(p, x);
            bytes.putInt(p + 4, y);
            bytes.putInt(p + 8, z);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Vector3i value) {
            put(buffer, position, value.x, value.y, value.z);
        }

        @Override
        protected final Vector3i read(DataBuffer buffer, int position, Vector3i store) {
            if (store == null) {
                store = new Vector3i();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.x = bytes.getInt(position);
            store.y = bytes.getInt(position + 4);
            store.z = bytes.getInt(position + 8);
            return store;
        }

        /**
         * Writes x, y and z.
         *
         * @param x x component
         * @param y y component
         * @param z z component
         */
        public void set(int x, int y, int z) {
            put(target(), offset(), x, y, z);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 2]} as x, y and z.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(int[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2]);
        }

        /**
         * Reads into 3 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(int[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public int[] get(int[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getInt(p);
            dst[dstOffset + 1] = bytes.getInt(p + 4);
            dst[dstOffset + 2] = bytes.getInt(p + 8);
            return dst;
        }

    }

    /**
     * Field holding an {@code ivec4}, laid out by the std140 rules.
     */
    public static class Vec4iField extends Field<Vector4i> implements FieldKind.Vec4i {

        /** Size of the field, in bytes. */
        public static final int SIZE = 4 * Integer.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public Vec4iField() {
            this(new Vector4i());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Vec4iField(Vector4i alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, int x, int y, int z, int w) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, x, y, z, w);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 16 : outOfBounds(p, 16, buffer);
            address += p;
            MemoryUtil.memPutInt(address, x);
            MemoryUtil.memPutInt(address + 4, y);
            MemoryUtil.memPutInt(address + 8, z);
            MemoryUtil.memPutInt(address + 12, w);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, int x, int y, int z, int w) {
            bytes.limit(bytes.capacity());
            bytes.putInt(p, x);
            bytes.putInt(p + 4, y);
            bytes.putInt(p + 8, z);
            bytes.putInt(p + 12, w);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Vector4i value) {
            put(buffer, position, value.x, value.y, value.z, value.w);
        }

        @Override
        protected final Vector4i read(DataBuffer buffer, int position, Vector4i store) {
            if (store == null) {
                store = new Vector4i();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.x = bytes.getInt(position);
            store.y = bytes.getInt(position + 4);
            store.z = bytes.getInt(position + 8);
            store.w = bytes.getInt(position + 12);
            return store;
        }

        /**
         * Writes x, y, z and w.
         *
         * @param w w component
         * @param x x component
         * @param y y component
         * @param z z component
         */
        public void set(int x, int y, int z, int w) {
            put(target(), offset(), x, y, z, w);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 3]} as x, y, z and w.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(int[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2], src[srcOffset + 3]);
        }

        /**
         * Reads into 4 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(int[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public int[] get(int[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getInt(p);
            dst[dstOffset + 1] = bytes.getInt(p + 4);
            dst[dstOffset + 2] = bytes.getInt(p + 8);
            dst[dstOffset + 3] = bytes.getInt(p + 12);
            return dst;
        }

    }

    /**
     * Field holding a {@code mat3}, laid out by the std140 rules: three columns, each padded to a
     * {@code vec4}.
     */
    public static class Mat3Field extends Field<Matrix3f> implements FieldKind.Mat3 {

        /** Size of the field, in bytes. */
        public static final int SIZE = 12 * Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public Mat3Field() {
            this(new Matrix3f());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Mat3Field(Matrix3f alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float m00, float m01, float m02, float m10, float m11,
                float m12, float m20, float m21, float m22) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, m00, m01, m02, m10, m11, m12, m20, m21, m22);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 44 : outOfBounds(p, 44, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, m00);
            MemoryUtil.memPutFloat(address + 16, m01);
            MemoryUtil.memPutFloat(address + 32, m02);
            MemoryUtil.memPutFloat(address + 4, m10);
            MemoryUtil.memPutFloat(address + 20, m11);
            MemoryUtil.memPutFloat(address + 36, m12);
            MemoryUtil.memPutFloat(address + 8, m20);
            MemoryUtil.memPutFloat(address + 24, m21);
            MemoryUtil.memPutFloat(address + 40, m22);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float m00, float m01, float m02, float m10,
                float m11, float m12, float m20, float m21, float m22) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, m00);
            bytes.putFloat(p + 16, m01);
            bytes.putFloat(p + 32, m02);
            bytes.putFloat(p + 4, m10);
            bytes.putFloat(p + 20, m11);
            bytes.putFloat(p + 36, m12);
            bytes.putFloat(p + 8, m20);
            bytes.putFloat(p + 24, m21);
            bytes.putFloat(p + 40, m22);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Matrix3f value) {
            buffer.region(position, SIZE).putStd(value);
        }

        @Override
        protected final Matrix3f read(DataBuffer buffer, int position, Matrix3f store) {
            return buffer.region(position, SIZE).getStd(store != null ? store : new Matrix3f());
        }

        /**
         * Writes the elements of a matrix in row-major order. The buffer holds the matrix
         * column-major.
         *
         * @param m00 element at row 0, column 0
         * @param m01 element at row 0, column 1
         * @param m02 element at row 0, column 2
         * @param m10 element at row 1, column 0
         * @param m11 element at row 1, column 1
         * @param m12 element at row 1, column 2
         * @param m20 element at row 2, column 0
         * @param m21 element at row 2, column 1
         * @param m22 element at row 2, column 2
         */
        public void set(float m00, float m01, float m02, float m10, float m11, float m12, float m20, float m21,
                float m22) {
            put(target(), offset(), m00, m01, m02, m10, m11, m12, m20, m21, m22);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 8]} as the elements of a matrix
         * in row-major order. The buffer holds the matrix column-major.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2], src[srcOffset + 3],
                    src[srcOffset + 4], src[srcOffset + 5], src[srcOffset + 6], src[srcOffset + 7], src[srcOffset + 8]);
        }

        /**
         * Reads into 9 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(float[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getFloat(p);
            dst[dstOffset + 1] = bytes.getFloat(p + 16);
            dst[dstOffset + 2] = bytes.getFloat(p + 32);
            dst[dstOffset + 3] = bytes.getFloat(p + 4);
            dst[dstOffset + 4] = bytes.getFloat(p + 20);
            dst[dstOffset + 5] = bytes.getFloat(p + 36);
            dst[dstOffset + 6] = bytes.getFloat(p + 8);
            dst[dstOffset + 7] = bytes.getFloat(p + 24);
            dst[dstOffset + 8] = bytes.getFloat(p + 40);
            return dst;
        }

    }

    /**
     * Field holding a {@code mat4}, laid out by the std140 rules: four columns of four floats.
     */
    public static class Mat4Field extends Field<Matrix4f> implements FieldKind.Mat4 {

        /** Size of the field, in bytes. */
        public static final int SIZE = 16 * Float.BYTES;
        /** Alignment of the field, in bytes. */
        public static final int ALIGNMENT = 16;

        /**
         * Creates a field.
         */
        public Mat4Field() {
            this(new Matrix4f());
        }

        /**
         * Creates a field.
         *
         * @param alias object {@link #get()} reads into and returns (not null)
         */
        public Mat4Field(Matrix4f alias) {
            super(alias);
        }

        @Override
        public final int alignment() {
            return ALIGNMENT;
        }

        @Override
        public final int size() {
            return SIZE;
        }

        private static void put(DataBuffer buffer, int p, float m00, float m01, float m02, float m03, float m10,
                float m11, float m12, float m13, float m20, float m21, float m22, float m23, float m30, float m31,
                float m32, float m33) {
            buffer.getTracker().add(p, SIZE);
            long address = buffer.getBaseAddress();
            if (address == 0L) {
                putBytes(buffer.getBytes(), p, m00, m01, m02, m03, m10, m11, m12, m13, m20, m21, m22, m23, m30,
                        m31, m32, m33);
                return;
            }
            assert p >= 0 && p <= buffer.capacity() - 64 : outOfBounds(p, 64, buffer);
            address += p;
            MemoryUtil.memPutFloat(address, m00);
            MemoryUtil.memPutFloat(address + 16, m01);
            MemoryUtil.memPutFloat(address + 32, m02);
            MemoryUtil.memPutFloat(address + 48, m03);
            MemoryUtil.memPutFloat(address + 4, m10);
            MemoryUtil.memPutFloat(address + 20, m11);
            MemoryUtil.memPutFloat(address + 36, m12);
            MemoryUtil.memPutFloat(address + 52, m13);
            MemoryUtil.memPutFloat(address + 8, m20);
            MemoryUtil.memPutFloat(address + 24, m21);
            MemoryUtil.memPutFloat(address + 40, m22);
            MemoryUtil.memPutFloat(address + 56, m23);
            MemoryUtil.memPutFloat(address + 12, m30);
            MemoryUtil.memPutFloat(address + 28, m31);
            MemoryUtil.memPutFloat(address + 44, m32);
            MemoryUtil.memPutFloat(address + 60, m33);
        }

        /**
         * Writes through the {@code ByteBuffer}, for buffers without an address. Kept out of
         * {@code put}, so {@code put} stays small enough for the JIT to inline.
         */
        private static void putBytes(ByteBuffer bytes, int p, float m00, float m01, float m02, float m03,
                float m10, float m11, float m12, float m13, float m20, float m21, float m22, float m23, float m30,
                float m31, float m32, float m33) {
            bytes.limit(bytes.capacity());
            bytes.putFloat(p, m00);
            bytes.putFloat(p + 16, m01);
            bytes.putFloat(p + 32, m02);
            bytes.putFloat(p + 48, m03);
            bytes.putFloat(p + 4, m10);
            bytes.putFloat(p + 20, m11);
            bytes.putFloat(p + 36, m12);
            bytes.putFloat(p + 52, m13);
            bytes.putFloat(p + 8, m20);
            bytes.putFloat(p + 24, m21);
            bytes.putFloat(p + 40, m22);
            bytes.putFloat(p + 56, m23);
            bytes.putFloat(p + 12, m30);
            bytes.putFloat(p + 28, m31);
            bytes.putFloat(p + 44, m32);
            bytes.putFloat(p + 60, m33);
        }

        @Override
        protected final void write(DataBuffer buffer, int position, Matrix4f value) {
            put(buffer, position,
                    value.m00, value.m01, value.m02, value.m03,
                    value.m10, value.m11, value.m12, value.m13,
                    value.m20, value.m21, value.m22, value.m23,
                    value.m30, value.m31, value.m32, value.m33);
        }

        @Override
        protected final Matrix4f read(DataBuffer buffer, int position, Matrix4f store) {
            if (store == null) {
                store = new Matrix4f();
            }
            ByteBuffer bytes = buffer.getBytes();
            store.m00 = bytes.getFloat(position);
            store.m01 = bytes.getFloat(position + 16);
            store.m02 = bytes.getFloat(position + 32);
            store.m03 = bytes.getFloat(position + 48);
            store.m10 = bytes.getFloat(position + 4);
            store.m11 = bytes.getFloat(position + 20);
            store.m12 = bytes.getFloat(position + 36);
            store.m13 = bytes.getFloat(position + 52);
            store.m20 = bytes.getFloat(position + 8);
            store.m21 = bytes.getFloat(position + 24);
            store.m22 = bytes.getFloat(position + 40);
            store.m23 = bytes.getFloat(position + 56);
            store.m30 = bytes.getFloat(position + 12);
            store.m31 = bytes.getFloat(position + 28);
            store.m32 = bytes.getFloat(position + 44);
            store.m33 = bytes.getFloat(position + 60);
            return store;
        }

        /**
         * Writes the elements of a matrix in row-major order. This is the order {@link
         * Matrix4f#extract} and the scene's transform data use; the buffer holds the matrix
         * column-major.
         *
         * @param m00 element at row 0, column 0
         * @param m01 element at row 0, column 1
         * @param m02 element at row 0, column 2
         * @param m03 element at row 0, column 3
         * @param m10 element at row 1, column 0
         * @param m11 element at row 1, column 1
         * @param m12 element at row 1, column 2
         * @param m13 element at row 1, column 3
         * @param m20 element at row 2, column 0
         * @param m21 element at row 2, column 1
         * @param m22 element at row 2, column 2
         * @param m23 element at row 2, column 3
         * @param m30 element at row 3, column 0
         * @param m31 element at row 3, column 1
         * @param m32 element at row 3, column 2
         * @param m33 element at row 3, column 3
         */
        public void set(float m00, float m01, float m02, float m03, float m10, float m11, float m12, float m13,
                float m20, float m21, float m22, float m23, float m30, float m31, float m32, float m33) {
            put(target(), offset(), m00, m01, m02, m03, m10, m11, m12, m13, m20, m21, m22, m23, m30, m31, m32, m33);
        }

        /**
         * Writes {@code src[srcOffset]} to {@code src[srcOffset + 15]} as the elements of a matrix
         * in row-major order. This is the order {@link Matrix4f#extract} and the scene's transform
         * data use; the buffer holds the matrix column-major.
         *
         * @param src source array
         * @param srcOffset index of the first element to read
         */
        public void set(float[] src, int srcOffset) {
            put(target(), offset(), src[srcOffset], src[srcOffset + 1], src[srcOffset + 2], src[srcOffset + 3],
                    src[srcOffset + 4], src[srcOffset + 5], src[srcOffset + 6], src[srcOffset + 7], src[srcOffset + 8],
                    src[srcOffset + 9], src[srcOffset + 10], src[srcOffset + 11], src[srcOffset + 12],
                    src[srcOffset + 13], src[srcOffset + 14], src[srcOffset + 15]);
        }

        /**
         * Reads into 16 consecutive elements of {@code dst}, starting at {@code dstOffset}, in the
         * order of {@link #set(float[], int)}.
         *
         * @param dst destination array
         * @param dstOffset index of the first element to write
         * @return {@code dst}
         */
        public float[] get(float[] dst, int dstOffset) {
            ByteBuffer bytes = readBytes();
            int p = offset();
            dst[dstOffset] = bytes.getFloat(p);
            dst[dstOffset + 1] = bytes.getFloat(p + 16);
            dst[dstOffset + 2] = bytes.getFloat(p + 32);
            dst[dstOffset + 3] = bytes.getFloat(p + 48);
            dst[dstOffset + 4] = bytes.getFloat(p + 4);
            dst[dstOffset + 5] = bytes.getFloat(p + 20);
            dst[dstOffset + 6] = bytes.getFloat(p + 36);
            dst[dstOffset + 7] = bytes.getFloat(p + 52);
            dst[dstOffset + 8] = bytes.getFloat(p + 8);
            dst[dstOffset + 9] = bytes.getFloat(p + 24);
            dst[dstOffset + 10] = bytes.getFloat(p + 40);
            dst[dstOffset + 11] = bytes.getFloat(p + 56);
            dst[dstOffset + 12] = bytes.getFloat(p + 12);
            dst[dstOffset + 13] = bytes.getFloat(p + 28);
            dst[dstOffset + 14] = bytes.getFloat(p + 44);
            dst[dstOffset + 15] = bytes.getFloat(p + 60);
            return dst;
        }

    }

}
