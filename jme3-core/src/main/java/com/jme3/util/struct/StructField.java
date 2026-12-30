package com.jme3.util.struct;

import com.jme3.math.FastMath;
import com.jme3.buffer.BufferDescription;

/**
 * Struct member that serializes and deserializes values to native memory like a standard
 * C-style struct member.
 */
public interface StructField extends BufferDescription {

    /**
     * Makes this field a member of a root struct, positioned by the root's binding.
     *
     * @param root root struct
     * @param offset byte offset added to the field's offset within the root
     */
    void bindToRoot(Struct root, int offset);

    /**
     * Returns the offset of this field within its root struct.
     *
     * @return byte offset
     */
    int rootStructOffset();

    /**
     * Gets the alignment in bytes of this field.
     *
     * @return alignment in bytes
     */
    int alignment();

    /**
     * Gets the size of this field aligned up to the nearest multiple of its alignment.
     *
     * @return aligned size in bytes
     */
    default int alignedSize() {
        return FastMath.alignToPowerOfTwo(size(), alignment());
    }

}
