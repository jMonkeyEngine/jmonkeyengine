package com.jme3.buffer;

import com.jme3.math.*;
import com.jme3.memory.MemoryProp;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.memory.MemoryTracker;
import com.jme3.memory.NullMemoryTracker;
import com.jme3.memory.SliceMemoryTracker;
import com.jme3.commands.CommandBuffer;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * {@link GpuBuffer} wrapping a {@link java.nio.ByteBuffer} in host memory, with typed relative and
 * absolute reads and writes.
 *
 * <p>Every write marks the bytes it changes with the buffer's {@link MemoryTracker}, so owners can
 * later copy only what changed to the device. Methods that move the position or limit return {@code
 * this} for chaining.
 */
public class DataBuffer implements GpuBuffer {

    private static final int VEC2 = Float.BYTES * 2;
    private static final int VEC3 = Float.BYTES * 3;
    private static final int VEC4 = Float.BYTES * 4;

    private final ByteBuffer buffer;
    private final long baseAddress;
    private MemoryTracker tracker;
    private int markedPos = -1;
    private int markedLim = -1;

    /**
     * Creates a data buffer whose writes are not tracked.
     *
     * @param buffer buffer to wrap
     */
    public DataBuffer(ByteBuffer buffer) {
        this(buffer, NullMemoryTracker.INSTANCE);
    }

    /**
     * Creates a data buffer.
     *
     * @param buffer buffer to wrap
     * @param tracker tracker marking the bytes written
     */
    public DataBuffer(ByteBuffer buffer, MemoryTracker tracker) {
        this.buffer = buffer;
        this.tracker = tracker;
        // looked up once: the memory of a direct buffer never moves
        baseAddress = buffer.isDirect() && buffer.order() == ByteOrder.nativeOrder() ? MemoryUtil.memAddress0(buffer) : 0L;
    }

    /**
     * Returns the address of the buffer's position.
     *
     * @return memory address
     */
    /**
     * Reads an address at the position, advancing it.
     *
     * @return value read
     */
    public long getAddress() {
        return MemoryUtil.memAddress(buffer);
    }

    /**
     * Gets the address of byte 0 of this buffer, whatever its position, for writing it with
     * unchecked stores in native byte order.
     *
     * <p>Only buffers that can be written that way have an address: direct buffers whose byte
     * order was native when this was created. Changing the order of {@link #getBytes()}
     * afterwards does not change this.</p>
     *
     * @return address of byte 0, or 0 if this buffer is not direct and in native byte order
     */
    public long getBaseAddress() {
        return baseAddress;
    }

    /**
     * Returns the bytes.
     *
     * @return bytes
     */
    public ByteBuffer getBytes() {
        return buffer;
    }

    /**
     * Sets the tracker.
     *
     * @param tracker tracker
     */
    public void setTracker(MemoryTracker tracker) {
        this.tracker = tracker;
    }

    /**
     * Returns the tracker.
     *
     * @return tracker
     */
    public MemoryTracker getTracker() {
        return tracker;
    }

    /**
     * Copies regions of this buffer to another, marking them written in the destination.
     *
     * @param dst destination
     * @param copy regions to copy
     * @return {@code this}
     */
    public DataBuffer copyTo(DataBuffer dst, BufferCopy copy) {
        dst.getTracker().addDst(copy);
        DataBuffer src = duplicate();
        dst = dst.duplicate();
        for (BufferCopy.Region r : copy.getRegions()) {
            src.region(r.getSrcOffset(), r.getSize());
            dst.region(r.getDstOffset(), r.getSize());
            MemoryUtil.memCopy(src.getBytes(), dst.getBytes());
        }
        return this;
    }

    /**
     * Copies the remaining bytes to the destination's position, marking them written.
     *
     * @param dst destination
     * @return {@code this}
     */
    public DataBuffer copyTo(DataBuffer dst) {
        MemoryUtil.memCopy(buffer, dst.getBytes());
        dst.tracker.add(dst.position(), Math.min(remaining(), dst.remaining()));
        return this;
    }

    /**
     * Copies the whole buffer to the start of another, ignoring positions and limits.
     *
     * @param dst destination
     * @return {@code this}
     */
    public DataBuffer copyAllTo(DataBuffer dst) {
        DataBuffer src = duplicate().clear();
        dst = dst.duplicate().clear();
        MemoryUtil.memCopy(src.getBytes(), dst.getBytes());
        dst.tracker.add(0, Math.min(src.capacity(), dst.capacity()));
        return this;
    }

    /**
     * Marks a range as written.
     *
     * @param offset byte offset
     * @param size size in bytes
     * @return {@code this}
     */
    public DataBuffer stage(int offset, int size) {
        tracker.add(offset, size);
        return this;
    }

    /**
     * Marks the remaining bytes as written.
     *
     * @return {@code this}
     */
    public DataBuffer stage() {
        tracker.add(buffer.position(), buffer.remaining());
        return this;
    }

    /**
     * Clears every range marked as written.
     *
     * @return {@code this}
     */
    public DataBuffer clearStaging() {
        tracker.clear();
        return this;
    }

    /**
     * Sets the position.
     *
     * @param p position
     * @return {@code this}
     */
    public DataBuffer position(int p) {
        buffer.position(p);
        return this;
    }

    /**
     * Sets the limit.
     *
     * @param p limit
     * @return {@code this}
     */
    public DataBuffer limit(int p) {
        buffer.limit(p);
        return this;
    }

    // the limit is set before the position throughout, so a region past the current limit can be
    // selected: a position beyond the limit is rejected, whereas a limit below the position only
    // pulls the position back to it

    /**
     * Sets the position to {@code p} and the limit to {@code l}, whatever they were before.
     *
     * @param p position
     * @param l limit, at least {@code p}
     * @return this buffer
     */
    public DataBuffer range(int p, int l) {
        buffer.limit(l).position(p);
        return this;
    }

    /**
     * Sets the position to {@code p} and the limit to {@code p + size}, whatever they were before.
     *
     * @param p position
     * @param size bytes between the position and the limit
     * @return this buffer
     */
    public DataBuffer region(int p, int size) {
        buffer.limit(p + size).position(p);
        return this;
    }

    /**
     * Moves the position forward and sets the limit after it.
     *
     * @param offset bytes to move the position forward
     * @param size bytes between the new position and the limit
     * @return {@code this}
     */
    public DataBuffer offset(int offset, int size) {
        int p = buffer.position() + offset;
        buffer.limit(p + size).position(p);
        return this;
    }

    /**
     * Moves the position forward.
     *
     * @param offset bytes to move forward
     * @return {@code this}
     */
    public DataBuffer offset(int offset) {
        buffer.position(buffer.position() + offset);
        return this;
    }

    /**
     * Sets the limit relative to the position.
     *
     * @param size bytes between the position and the limit
     * @return {@code this}
     */
    public DataBuffer size(int size) {
        buffer.limit(buffer.position() + size);
        return this;
    }

    /**
     * Flips the buffer: the limit becomes the position, and the position becomes 0.
     *
     * @return {@code this}
     */
    public DataBuffer flip() {
        buffer.flip();
        return this;
    }

    /**
     * Clears the buffer: the position becomes 0, the limit the capacity, and the marks are
     * discarded.
     *
     * @return {@code this}
     */
    public DataBuffer clear() {
        buffer.clear();
        markedPos = markedLim = -1;
        return this;
    }

    /**
     * Marks the position and limit.
     *
     * @return {@code this}
     */
    public DataBuffer mark() {
        markedPos = buffer.position();
        markedLim = buffer.limit();
        return this;
    }

    /**
     * Marks the position.
     *
     * @return {@code this}
     */
    public DataBuffer markPosition() {
        markedPos = buffer.position();
        return this;
    }

    /**
     * Marks the limit.
     *
     * @return {@code this}
     */
    public DataBuffer markLimit() {
        markedLim = buffer.position();
        return this;
    }

    /**
     * Restores the marked position and limit.
     *
     * @return {@code this}
     */
    public DataBuffer reset() {
        buffer.limit(markedLim).position(markedPos);
        return this;
    }

    /**
     * Restores the marked position.
     *
     * @return {@code this}
     */
    public DataBuffer resetPosition() {
        buffer.position(markedPos);
        return this;
    }

    /**
     * Restores the marked limit.
     *
     * @return {@code this}
     */
    public DataBuffer resetLimit() {
        buffer.limit(markedLim);
        return this;
    }

    /**
     * Creates a buffer sharing a range of this one's memory, whose writes are tracked by this
     * buffer's tracker.
     *
     * @param p start of the range
     * @param l end of the range
     * @return new buffer
     */
    public DataBuffer slice(int p, int l) {
        // sliced from a duplicate, so this buffer's position and limit are never touched
        ByteBuffer dup = buffer.duplicate();
        dup.clear();
        dup.limit(l).position(p);
        return new DataBuffer(keepOrder(dup.slice()), new SliceMemoryTracker(tracker, p, l - p));
    }

    /**
     * Creates a buffer sharing the remaining memory, whose writes are tracked by this buffer's
     * tracker.
     *
     * @return new buffer
     */
    public DataBuffer slice() {
        return new DataBuffer(keepOrder(buffer.slice()), new SliceMemoryTracker(tracker, buffer.position(), buffer.remaining()));
    }

    /**
     * Creates a buffer sharing this one's memory and tracker, with its own position and limit.
     *
     * @return new buffer
     */
    public DataBuffer duplicate() {
        return new DataBuffer(keepOrder(buffer.duplicate()), tracker);
    }

    /**
     * ByteBuffer slices and duplicates are always big-endian, whatever the order of the buffer
     * they come from, so the order is restored for them to read and write data the same way.
     */
    private ByteBuffer keepOrder(ByteBuffer derived) {
        return derived.order(buffer.order());
    }

    /**
     * Returns the position.
     *
     * @return position
     */
    public int position() {
        return buffer.position();
    }

    /**
     * Returns the limit.
     *
     * @return limit
     */
    public int limit() {
        return buffer.limit();
    }

    @Override
    public int capacity() {
        return buffer.capacity();
    }

    /**
     * Returns the bytes between the position and the limit.
     *
     * @return remaining bytes
     */
    public int remaining() {
        return buffer.remaining();
    }

    /**
     * Writes a byte at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putByte(int p, byte v) {
        buffer.put(p, v);
        tracker.add(p, Byte.BYTES);
        return this;
    }

    /**
     * Writes a short at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putShort(int p, short v) {
        buffer.putShort(p, v);
        tracker.add(p, Short.BYTES);
        return this;
    }

    /**
     * Writes an int at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putInt(int p, int v) {
        buffer.putInt(p, v);
        tracker.add(p, Integer.BYTES);
        return this;
    }

    /**
     * Writes a float at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putFloat(int p, float v) {
        buffer.putFloat(p, v);
        tracker.add(p, Float.BYTES);
        return this;
    }

    /**
     * Writes a double at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putDouble(int p, double v) {
        buffer.putDouble(p, v);
        tracker.add(p, Double.BYTES);
        return this;
    }

    /**
     * Writes a long at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putLong(int p, long v) {
        buffer.putLong(p, v);
        tracker.add(p, Long.BYTES);
        return this;
    }

    /**
     * Writes a byte at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putByte(byte v) {
        tracker.add(buffer.position(), Byte.BYTES);
        buffer.put(v);
        return this;
    }

    /**
     * Writes a short at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putShort(short v) {
        tracker.add(buffer.position(), Short.BYTES);
        buffer.putShort(v);
        return this;
    }

    /**
     * Writes an int at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putInt(int v) {
        tracker.add(buffer.position(), Integer.BYTES);
        buffer.putInt(v);
        return this;
    }

    /**
     * Writes a float at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putFloat(float v) {
        tracker.add(buffer.position(), Float.BYTES);
        buffer.putFloat(v);
        return this;
    }

    /**
     * Writes a double at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putDouble(double v) {
        tracker.add(buffer.position(), Double.BYTES);
        buffer.putDouble(v);
        return this;
    }

    /**
     * Writes a long at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putLong(long v) {
        tracker.add(buffer.position(), Long.BYTES);
        buffer.putLong(v);
        return this;
    }

    /**
     * Writes bytes at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int p, byte[] v) {
        int pos = buffer.position();
        buffer.position(p).put(v).position(pos);
        tracker.add(p, v.length);
        return this;
    }

    /**
     * Writes shorts at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int p, short[] v) {
        for (int i = 0; i < v.length; i++) {
            buffer.putShort(p + (i << 1), v[i]);
        }
        tracker.add(p, v.length << 1);
        return this;
    }

    /**
     * Writes ints at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int p, int[] v) {
        for (int i = 0; i < v.length; i++) {
            buffer.putInt(p + (i << 2), v[i]);
        }
        tracker.add(p, v.length << 2);
        return this;
    }

    /**
     * Writes floats at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int p, float[] v) {
        for (int i = 0; i < v.length; i++) {
            buffer.putFloat(p + (i << 2), v[i]);
        }
        tracker.add(p, v.length << 2);
        return this;
    }

    /**
     * Writes doubles at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int p, double[] v) {
        for (int i = 0; i < v.length; i++) {
            buffer.putDouble(p + (i << 3), v[i]);
        }
        tracker.add(p, v.length << 3);
        return this;
    }

    /**
     * Writes longs at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int p, long[] v) {
        for (int i = 0; i < v.length; i++) {
            buffer.putLong(p + (i << 3), v[i]);
        }
        tracker.add(p, v.length << 3);
        return this;
    }

    /**
     * Writes bytes at the position, advancing it, marking the bytes written for staging.
     *
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(byte[] v) {
        tracker.add(buffer.position(), v.length);
        buffer.put(v);
        return this;
    }

    /**
     * Writes shorts at the position, advancing it, marking the bytes written for staging.
     *
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(short[] v) {
        tracker.add(buffer.position(), v.length << 1);
        for (short a : v) {
            buffer.putShort(a);
        }
        return this;
    }

    /**
     * Writes ints at the position, advancing it, marking the bytes written for staging.
     *
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(int[] v) {
        tracker.add(buffer.position(), v.length << 2);
        for (int a : v) {
            buffer.putInt(a);
        }
        return this;
    }

    /**
     * Writes floats at the position, advancing it, marking the bytes written for staging.
     *
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(float[] v) {
        tracker.add(buffer.position(), v.length << 2);
        for (float a : v) {
            buffer.putFloat(a);
        }
        return this;
    }

    /**
     * Writes doubles at the position, advancing it, marking the bytes written for staging.
     *
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(double[] v) {
        tracker.add(buffer.position(), v.length << 3);
        for (double a : v) {
            buffer.putDouble(a);
        }
        return this;
    }

    /**
     * Writes longs at the position, advancing it, marking the bytes written for staging.
     *
     * @param v values to write
     * @return {@code this}
     */
    public DataBuffer put(long[] v) {
        tracker.add(buffer.position(), v.length << 3);
        for (long a : v) {
            buffer.putLong(a);
        }
        return this;
    }

    /**
     * Writes a vector at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(int p, Vector2f v) {
        buffer.putFloat(p, v.x).putFloat(p + Float.BYTES, v.y);
        tracker.add(p, VEC2);
        return this;
    }

    /**
     * Writes a vector at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(int p, Vector3f v) {
        buffer.putFloat(p, v.x).putFloat(p + Float.BYTES, v.y).putFloat(p + VEC2, v.z);
        tracker.add(p, VEC3);
        return this;
    }

    /**
     * Writes a vector at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(int p, Vector4f v) {
        buffer.putFloat(p, v.x).putFloat(p + Float.BYTES, v.y).putFloat(p + VEC2, v.z).putFloat(p + VEC3, v.w);
        tracker.add(p, VEC4);
        return this;
    }

    /**
     * Writes a color at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(int p, ColorRGBA v) {
        buffer.putFloat(p, v.r).putFloat(p + Float.BYTES, v.g).putFloat(p + VEC2, v.b).putFloat(p + VEC3, v.a);
        tracker.add(p, VEC4);
        return this;
    }

    /**
     * Writes a matrix as nine packed floats at byte offset {@code p}, marking the bytes written for
     * staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(int p, Matrix3f v) {
        int pos = buffer.position();
        v.writeToPackedBuffer(buffer.position(p));
        buffer.position(pos);
        tracker.add(p, VEC3 * 3);
        return this;
    }

    /**
     * Writes a matrix in std140 layout at byte offset {@code p}, marking the bytes written for
     * staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putStd(int p, Matrix3f v) {
        int pos = buffer.position();
        v.writeToStdBuffer(buffer.position(p));
        buffer.position(pos);
        tracker.add(p, VEC4 * 3);
        return this;
    }

    /**
     * Writes a matrix at byte offset {@code p}, marking the bytes written for staging.
     *
     * @param p byte offset
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(int p, Matrix4f v) {
        int pos = buffer.position();
        v.writeToBuffer(buffer.position(p));
        buffer.position(pos);
        tracker.add(p, VEC4 << 2);
        return this;
    }

    /**
     * Writes a matrix as nine packed floats at the position, advancing it, marking the bytes
     * written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(Matrix3f v) {
        tracker.add(buffer.position(), VEC3 * 3);
        v.writeToPackedBuffer(buffer);
        return this;
    }

    /**
     * Writes a matrix in std140 layout at the position, advancing it, marking the bytes written for
     * staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer putStd(Matrix3f v) {
        tracker.add(buffer.position(), VEC4 * 3);
        v.writeToStdBuffer(buffer);
        return this;
    }

    /**
     * Writes a matrix at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(Matrix4f v) {
        tracker.add(buffer.position(), VEC4 << 2);
        v.writeToBuffer(buffer);
        return this;
    }

    /**
     * Writes a vector at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(Vector2f v) {
        tracker.add(buffer.position(), VEC2);
        buffer.putFloat(v.x).putFloat(v.y);
        return this;
    }

    /**
     * Writes a vector at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(Vector3f v) {
        tracker.add(buffer.position(), VEC3);
        buffer.putFloat(v.x).putFloat(v.y).putFloat(v.z);
        return this;
    }

    /**
     * Writes a vector at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(Vector4f v) {
        tracker.add(buffer.position(), VEC4);
        buffer.putFloat(v.x).putFloat(v.y).putFloat(v.z).putFloat(v.w);
        return this;
    }

    /**
     * Writes a color at the position, advancing it, marking the bytes written for staging.
     *
     * @param v value to write
     * @return {@code this}
     */
    public DataBuffer put(ColorRGBA v) {
        tracker.add(buffer.position(), VEC4);
        buffer.putFloat(v.r).putFloat(v.g).putFloat(v.b).putFloat(v.a);
        return this;
    }

    /**
     * Reads a byte at byte offset {@code p}.
     *
     * @param p byte offset
     * @return value read
     */
    public byte getByte(int p) {
        return buffer.get(p);
    }

    /**
     * Reads a short at byte offset {@code p}.
     *
     * @param p byte offset
     * @return value read
     */
    public short getShort(int p) {
        return buffer.getShort(p);
    }

    /**
     * Reads an int at byte offset {@code p}.
     *
     * @param p byte offset
     * @return value read
     */
    public int getInt(int p) {
        return buffer.getInt(p);
    }

    /**
     * Reads a float at byte offset {@code p}.
     *
     * @param p byte offset
     * @return value read
     */
    public float getFloat(int p) {
        return buffer.getFloat(p);
    }

    /**
     * Reads a double at byte offset {@code p}.
     *
     * @param p byte offset
     * @return value read
     */
    public double getDouble(int p) {
        return buffer.getDouble(p);
    }

    /**
     * Reads a long at byte offset {@code p}.
     *
     * @param p byte offset
     * @return value read
     */
    public long getLong(int p) {
        return buffer.getLong(p);
    }

    /**
     * Reads a byte at the position, advancing it.
     *
     * @return value read
     */
    public byte getByte() {
        return buffer.get();
    }

    /**
     * Reads a short at the position, advancing it.
     *
     * @return value read
     */
    public short getShort() {
        return buffer.getShort();
    }

    /**
     * Reads an int at the position, advancing it.
     *
     * @return value read
     */
    public int getInt() {
        return buffer.getInt();
    }

    /**
     * Reads a float at the position, advancing it.
     *
     * @return value read
     */
    public float getFloat() {
        return buffer.getFloat();
    }

    /**
     * Reads a double at the position, advancing it.
     *
     * @return value read
     */
    public double getDouble() {
        return buffer.getDouble();
    }

    /**
     * Reads a long at the position, advancing it.
     *
     * @return value read
     */
    public long getLong() {
        return buffer.getLong();
    }

    /**
     * Reads bytes at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v array to store the result in
     * @return {@code v}
     */
    public byte[] get(int p, byte[] v) {
        int pos = buffer.position();
        buffer.position(p).get(v).position(pos);
        return v;
    }

    /**
     * Reads shorts at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v array to store the result in
     * @return {@code v}
     */
    public short[] get(int p, short[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getShort(p + (i << 1));
        }
        return v;
    }

    /**
     * Reads ints at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v array to store the result in
     * @return {@code v}
     */
    public int[] get(int p, int[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getInt(p + (i << 2));
        }
        return v;
    }

    /**
     * Reads floats at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v array to store the result in
     * @return {@code v}
     */
    public float[] get(int p, float[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getFloat(p + (i << 2));
        }
        return v;
    }

    /**
     * Reads doubles at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v array to store the result in
     * @return {@code v}
     */
    public double[] get(int p, double[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getDouble(p + (i << 3));
        }
        return v;
    }

    /**
     * Reads longs at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v array to store the result in
     * @return {@code v}
     */
    public long[] get(int p, long[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getLong(p + (i << 3));
        }
        return v;
    }

    /**
     * Reads bytes at the position, advancing it.
     *
     * @param v array to store the result in
     * @return {@code v}
     */
    public byte[] get(byte[] v) {
        buffer.get(v);
        return v;
    }

    /**
     * Reads shorts at the position, advancing it.
     *
     * @param v array to store the result in
     * @return {@code v}
     */
    public short[] get(short[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getShort();
        }
        return v;
    }

    /**
     * Reads ints at the position, advancing it.
     *
     * @param v array to store the result in
     * @return {@code v}
     */
    public int[] get(int[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getInt();
        }
        return v;
    }

    /**
     * Reads floats at the position, advancing it.
     *
     * @param v array to store the result in
     * @return {@code v}
     */
    public float[] get(float[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getFloat();
        }
        return v;
    }

    /**
     * Reads doubles at the position, advancing it.
     *
     * @param v array to store the result in
     * @return {@code v}
     */
    public double[] get(double[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getDouble();
        }
        return v;
    }

    /**
     * Reads longs at the position, advancing it.
     *
     * @param v array to store the result in
     * @return {@code v}
     */
    public long[] get(long[] v) {
        for (int i = 0; i < v.length; i++) {
            v[i] = buffer.getLong();
        }
        return v;
    }

    /**
     * Reads a vector at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public Vector2f get(int p, Vector2f v) {
        v.x = buffer.getFloat(p);
        v.y = buffer.getFloat(p + Float.BYTES);
        return v;
    }

    /**
     * Reads a vector at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public Vector3f get(int p, Vector3f v) {
        v.x = buffer.getFloat(p);
        v.y = buffer.getFloat(p + Float.BYTES);
        v.z = buffer.getFloat(p + VEC2);
        return v;
    }

    /**
     * Reads a vector at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public Vector4f get(int p, Vector4f v) {
        v.x = buffer.getFloat(p);
        v.y = buffer.getFloat(p + Float.BYTES);
        v.z = buffer.getFloat(p + VEC2);
        v.w = buffer.getFloat(p + VEC3);
        return v;
    }

    /**
     * Reads a color at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public ColorRGBA get(int p, ColorRGBA v) {
        v.r = buffer.getFloat(p);
        v.g = buffer.getFloat(p + Float.BYTES);
        v.b = buffer.getFloat(p + VEC2);
        v.a = buffer.getFloat(p + VEC3);
        return v;
    }

    /**
     * Reads a vector at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public Vector2f get(Vector2f v) {
        v.x = buffer.getFloat();
        v.y = buffer.getFloat();
        return v;
    }

    /**
     * Reads a vector at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public Vector3f get(Vector3f v) {
        v.x = buffer.getFloat();
        v.y = buffer.getFloat();
        v.z = buffer.getFloat();
        return v;
    }

    /**
     * Reads a vector at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public Vector4f get(Vector4f v) {
        v.x = buffer.getFloat();
        v.y = buffer.getFloat();
        v.z = buffer.getFloat();
        v.w = buffer.getFloat();
        return v;
    }

    /**
     * Reads a color at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public ColorRGBA get(ColorRGBA v) {
        v.r = buffer.getFloat();
        v.g = buffer.getFloat();
        v.b = buffer.getFloat();
        v.a = buffer.getFloat();
        return v;
    }

    /**
     * Reads a matrix as nine packed floats at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public Matrix3f get(int p, Matrix3f v) {
        int pos = buffer.position();
        v.readFromPackedBuffer(buffer.position(p));
        buffer.position(pos);
        return v;
    }

    /**
     * Reads a matrix in std140 layout at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public Matrix3f getStd(int p, Matrix3f v) {
        int pos = buffer.position();
        v.readFromStdBuffer(buffer.position(p));
        buffer.position(pos);
        return v;
    }

    /**
     * Reads a matrix at byte offset {@code p}.
     *
     * @param p byte offset
     * @param v object to store the result in
     * @return {@code v}
     */
    public Matrix4f get(int p, Matrix4f v) {
        int pos = buffer.position();
        v.readFromBuffer(buffer.position(p));
        buffer.position(pos);
        return v;
    }

    /**
     * Reads a matrix as nine packed floats at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public Matrix3f get(Matrix3f v) {
        v.readFromPackedBuffer(buffer);
        return v;
    }

    /**
     * Reads a matrix in std140 layout at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public Matrix3f getStd(Matrix3f v) {
        v.readFromStdBuffer(buffer);
        return v;
    }

    /**
     * Reads a matrix at the position, advancing it.
     *
     * @param v object to store the result in
     * @return {@code v}
     */
    public Matrix4f get(Matrix4f v) {
        v.readFromBuffer(buffer);
        return v;
    }

    @Override
    public void flushCache(CommandBuffer cmd) {}

    @Override
    public void invalidateCache(CommandBuffer cmd) {}

    @Override
    public int offset() {
        return 0;
    }

    @Override
    public long getHandle() {
        return MemoryUtil.NULL;
    }

    @Override
    public Flag<Role> getRoles() {
        return Flag.empty();
    }

    @Override
    public Flag<MemoryProp> getMemoryProperties() {
        return Flag.empty();
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return ResourceLifecycle.NULL;
    }

    @Override
    public DataBuffer cache() {
        return this;
    }

}
