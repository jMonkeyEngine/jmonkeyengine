package com.jme3.mesh;

import com.jme3.formats.EnumInterpreter;

/**
 * Integer type indices are packed as.
 */
public enum IndexType {

    /** 8-bit unsigned indices. */
    UInt8(Byte.BYTES),
    /** 16-bit unsigned indices. */
    UInt16(Short.BYTES),
    /** 32-bit unsigned indices. */
    UInt32(Integer.BYTES);

    private final int bytes;

    IndexType(int bytes) {
        this.bytes = bytes;
    }

    /**
     * Translates this type to an API value.
     *
     * @param interpreter API interpreter
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getIndexTypeEnum(this);
    }

    /**
     * Returns the bytes.
     *
     * @return bytes
     */
    public int getBytes() {
        return bytes;
    }

}
