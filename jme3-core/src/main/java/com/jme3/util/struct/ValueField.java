package com.jme3.util.struct;

/**
 * Struct field holding a value that can be read and written as an object.
 *
 * @param <T> value type
 */
public interface ValueField <T> extends StructField {

    /**
     * Writes a value.
     *
     * @param value value to write
     */
    void set(T value);

    /**
     * Reads the value.
     *
     * @param store object to read into, or null
     * @return value
     */
    T get(T store);

    /**
     * Reads the value into the field's alias.
     *
     * @return the alias
     */
    T get();

}
