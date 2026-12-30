/*
 * Copyright (c) 2009-2012 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.export;

import com.jme3.util.collections.IntMap;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Map;

/**
 * Reads the named fields of one {@link Savable} during import.
 *
 * <p>A savable gets its capsule from {@link JmeImporter#getCapsule(Savable)} in {@link
 * Savable#read(JmeImporter)}, then reads each field by the name it was written with. A field that
 * is absent, such as one written by an older version or omitted because it equalled its default,
 * reads as the supplied default value.
 *
 * @author Joshua Slack
 */
public interface InputCapsule {

    /**
     * Returns the version of a class in the savable's hierarchy that the data was saved with.
     *
     * @param clazz class in the savable's hierarchy
     * @return saved version, or 0 if unversioned
     */
    int getSavableVersion(Class<? extends Savable> clazz);
    
    // byte primitive

    /**
     * Reads a byte.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    byte readByte(String name, byte defVal) throws IOException;
    /**
     * Reads an array of bytes.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    byte[] readByteArray(String name, byte[] defVal) throws IOException;
    /**
     * Reads a 2D array of bytes.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    byte[][] readByteArray2D(String name, byte[][] defVal) throws IOException;

    // int primitive

    /**
     * Reads an int.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    int readInt(String name, int defVal) throws IOException;
    /**
     * Reads an array of ints.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    int[] readIntArray(String name, int[] defVal) throws IOException;
    /**
     * Reads a 2D array of ints.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    int[][] readIntArray2D(String name, int[][] defVal) throws IOException;


    // float primitive

    /**
     * Reads a float.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    float readFloat(String name, float defVal) throws IOException;
    /**
     * Reads an array of floats.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    float[] readFloatArray(String name, float[] defVal) throws IOException;
    /**
     * Reads a 2D array of floats.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    float[][] readFloatArray2D(String name, float[][] defVal) throws IOException;


    // double primitive

    /**
     * Reads a double.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    double readDouble(String name, double defVal) throws IOException;
    /**
     * Reads an array of doubles.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    double[] readDoubleArray(String name, double[] defVal) throws IOException;
    /**
     * Reads a 2D array of doubles.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    double[][] readDoubleArray2D(String name, double[][] defVal) throws IOException;


    // long primitive

    /**
     * Reads a long.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    long readLong(String name, long defVal) throws IOException;
    /**
     * Reads an array of longs.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    long[] readLongArray(String name, long[] defVal) throws IOException;
    /**
     * Reads a 2D array of longs.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    long[][] readLongArray2D(String name, long[][] defVal) throws IOException;


    // short primitive

    /**
     * Reads a short.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    short readShort(String name, short defVal) throws IOException;
    /**
     * Reads an array of shorts.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    short[] readShortArray(String name, short[] defVal) throws IOException;
    /**
     * Reads a 2D array of shorts.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    short[][] readShortArray2D(String name, short[][] defVal) throws IOException;


    // boolean primitive

    /**
     * Reads a boolean.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    boolean readBoolean(String name, boolean defVal) throws IOException;
    /**
     * Reads an array of booleans.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    boolean[] readBooleanArray(String name, boolean[] defVal) throws IOException;
    /**
     * Reads a 2D array of booleans.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    boolean[][] readBooleanArray2D(String name, boolean[][] defVal) throws IOException;


    // String

    /**
     * Reads a string.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    String readString(String name, String defVal) throws IOException;
    /**
     * Reads an array of strings.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    String[] readStringArray(String name, String[] defVal) throws IOException;
    /**
     * Reads a 2D array of strings.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    String[][] readStringArray2D(String name, String[][] defVal) throws IOException;


    // BitSet

    /**
     * Reads a bit set.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    BitSet readBitSet(String name, BitSet defVal) throws IOException;


    // Savable

    /**
     * Reads a savable.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    Savable readSavable(String name, Savable defVal) throws IOException;
    /**
     * Reads an array of savables.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    Savable[] readSavableArray(String name, Savable[] defVal) throws IOException;
    /**
     * Reads a 2D array of savables.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    Savable[][] readSavableArray2D(String name, Savable[][] defVal) throws IOException;


    // Lists

    /**
     * Reads a list of savables.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    ArrayList readSavableArrayList(String name, ArrayList defVal) throws IOException;
    /**
     * Reads an array of savable lists.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    ArrayList[] readSavableArrayListArray(String name, ArrayList[] defVal) throws IOException;
    /**
     * Reads a 2D array of savable lists.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    ArrayList[][] readSavableArrayListArray2D(String name, ArrayList[][] defVal) throws IOException;

    /**
     * Reads a list of float buffers.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    ArrayList<FloatBuffer> readFloatBufferArrayList(String name, ArrayList<FloatBuffer> defVal) throws IOException;
    /**
     * Reads a list of byte buffers.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    ArrayList<ByteBuffer> readByteBufferArrayList(String name, ArrayList<ByteBuffer> defVal) throws IOException;


    // Maps

    /**
     * Reads a map from savables to savables.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    Map<? extends Savable, ? extends Savable> readSavableMap(String name, Map<? extends Savable, ? extends Savable> defVal) throws IOException;
    /**
     * Reads a map from strings to savables.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    Map<String, ? extends Savable> readStringSavableMap(String name, Map<String, ? extends Savable> defVal) throws IOException;
    /**
     * Reads a map from ints to savables.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    IntMap<? extends Savable> readIntSavableMap(String name, IntMap<? extends Savable> defVal) throws IOException;


    // NIO BUFFERS

    /**
     * Reads a byte buffer.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    ByteBuffer readByteBuffer(String name, ByteBuffer defVal) throws IOException;
    /**
     * Reads a float buffer.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    @Deprecated
    FloatBuffer readFloatBuffer(String name, FloatBuffer defVal) throws IOException;
    /**
     * Reads an int buffer.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    @Deprecated
    IntBuffer readIntBuffer(String name, IntBuffer defVal) throws IOException;
    /**
     * Reads a short buffer.
     *
     * @param name field name
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    @Deprecated
    ShortBuffer readShortBuffer(String name, ShortBuffer defVal) throws IOException;


    // enums

    /**
     * Reads an enum constant.
     *
     * @param name field name
     * @param enumType enum class
     * @param <T> enum type
     * @param defVal value returned if the field is absent
     * @return the value read, or {@code defVal}
     * @throws IOException if reading fails
     */
    <T extends Enum<T>> T readEnum(String name, Class<T> enumType, T defVal) throws IOException;

}