package com.jme3.util.struct;

import com.jme3.math.FastMath;
import com.jme3.buffer.DataBuffer;

/**
 * Size, alignment, reading and writing of a field type within a {@link StructLayout}.
 *
 * @param <T> value type
 * @deprecated superseded by the field classes of {@link Std140Struct}, {@link Std430Struct} and
 *     {@link OptimalStruct}
 */
@Deprecated
public interface FieldDescription <T> {

    /**
     * Returns the size of the field.
     *
     * @return size in bytes
     */
    int getSize();

    /**
     * Returns the alignment of the field.
     *
     * @return alignment in bytes
     */
    int getAlignment();

    /**
     * Writes a value at the buffer's position.
     *
     * @param buffer buffer to write to
     * @param value value to write
     */
    void write(DataBuffer buffer, T value);

    /**
     * Reads a value at the buffer's position.
     *
     * @param buffer buffer to read from
     * @param store object to read into, or null
     * @return value read
     */
    T read(DataBuffer buffer, T store);

    /**
     * Returns the size rounded up to a multiple of the alignment.
     *
     * @return aligned size in bytes
     */
    default int getAlignedSize() {
        return FastMath.toMultipleOfPow2(getSize(), getAlignment());
    }

}
