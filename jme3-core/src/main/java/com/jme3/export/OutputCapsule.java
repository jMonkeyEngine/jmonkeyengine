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
import java.util.Arrays;
import java.util.BitSet;
import java.util.Map;

/**
 * Writes the named fields of one {@link Savable} during export.
 *
 * <p>A savable gets its capsule from {@link JmeExporter#getCapsule(Savable)} in {@link
 * Savable#write(JmeExporter)}, then writes each field under a name unique within the class. The
 * default passed with each value lets the exporter omit it; {@link InputCapsule} then returns the
 * same default when reading.
 *
 * @author Joshua Slack
 */
public interface OutputCapsule {

    // byte primitive

    /**
     * Writes a byte. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(byte value, String name, byte defVal) throws IOException;
    /**
     * Writes an array of bytes. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(byte[] value, String name, byte[] defVal) throws IOException;
    /**
     * Writes a 2D array of bytes. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(byte[][] value, String name, byte[][] defVal) throws IOException;


    // int primitive

    /**
     * Writes an int. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(int value, String name, int defVal) throws IOException;
    /**
     * Writes an array of ints. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(int[] value, String name, int[] defVal) throws IOException;
    /**
     * Writes a 2D array of ints. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(int[][] value, String name, int[][] defVal) throws IOException;


    // float primitive

    /**
     * Writes a float. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(float value, String name, float defVal) throws IOException;
    /**
     * Writes an array of floats. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(float[] value, String name, float[] defVal) throws IOException;
    /**
     * Writes a 2D array of floats. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(float[][] value, String name, float[][] defVal) throws IOException;


    // double primitive

    /**
     * Writes a double. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(double value, String name, double defVal) throws IOException;
    /**
     * Writes an array of doubles. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(double[] value, String name, double[] defVal) throws IOException;
    /**
     * Writes a 2D array of doubles. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(double[][] value, String name, double[][] defVal) throws IOException;


    // long primitive

    /**
     * Writes a long. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(long value, String name, long defVal) throws IOException;
    /**
     * Writes an array of longs. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(long[] value, String name, long[] defVal) throws IOException;
    /**
     * Writes a 2D array of longs. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(long[][] value, String name, long[][] defVal) throws IOException;


    // short primitive

    /**
     * Writes a short. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(short value, String name, short defVal) throws IOException;
    /**
     * Writes an array of shorts. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(short[] value, String name, short[] defVal) throws IOException;
    /**
     * Writes a 2D array of shorts. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(short[][] value, String name, short[][] defVal) throws IOException;


    // boolean primitive

    /**
     * Writes a boolean. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(boolean value, String name, boolean defVal) throws IOException;
    /**
     * Writes an array of booleans. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(boolean[] value, String name, boolean[] defVal) throws IOException;
    /**
     * Writes a 2D array of booleans. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(boolean[][] value, String name, boolean[][] defVal) throws IOException;


    // String

    /**
     * Writes a string. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(String value, String name, String defVal) throws IOException;
    /**
     * Writes an array of strings. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(String[] value, String name, String[] defVal) throws IOException;
    /**
     * Writes a 2D array of strings. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(String[][] value, String name, String[][] defVal) throws IOException;


    // BitSet

    /**
     * Writes a bit set. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(BitSet value, String name, BitSet defVal) throws IOException;


    // BinarySavable

    /**
     * Writes a savable. A value equal to {@code defVal} may be omitted.
     *
     * @param object value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(Savable object, String name, Savable defVal) throws IOException;
    /**
     * Writes an array of savables. A value equal to {@code defVal} may be omitted.
     *
     * @param objects value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(Savable[] objects, String name, Savable[] defVal) throws IOException;
    /**
     * Writes a 2D array of savables. A value equal to {@code defVal} may be omitted.
     *
     * @param objects value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(Savable[][] objects, String name, Savable[][] defVal) throws IOException;


    // ArrayLists

    /**
     * Writes a list of savables. A value equal to {@code defVal} may be omitted.
     *
     * @param array value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeSavableArrayList(ArrayList array, String name, ArrayList defVal) throws IOException;
    /**
     * Writes an array of savable lists. A value equal to {@code defVal} may be omitted.
     *
     * @param array value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeSavableArrayListArray(ArrayList[] array, String name, ArrayList[] defVal) throws IOException;
    /**
     * Writes a 2D array of savable lists. A value equal to {@code defVal} may be omitted.
     *
     * @param array value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeSavableArrayListArray2D(ArrayList[][] array, String name, ArrayList[][] defVal) throws IOException;

    /**
     * Writes a list of float buffers. A value equal to {@code defVal} may be omitted.
     *
     * @param array value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeFloatBufferArrayList(ArrayList<FloatBuffer> array, String name, ArrayList<FloatBuffer> defVal) throws IOException;
    /**
     * Writes a list of byte buffers. A value equal to {@code defVal} may be omitted.
     *
     * @param array value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeByteBufferArrayList(ArrayList<ByteBuffer> array, String name, ArrayList<ByteBuffer> defVal) throws IOException;


    // Maps

    /**
     * Writes a map from savables to savables. A value equal to {@code defVal} may be omitted.
     *
     * @param map value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeSavableMap(Map<? extends Savable, ? extends Savable> map, String name, Map<? extends Savable, ? extends Savable> defVal) throws IOException;
    /**
     * Writes a map from strings to savables. A value equal to {@code defVal} may be omitted.
     *
     * @param map value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeStringSavableMap(Map<String, ? extends Savable> map, String name, Map<String, ? extends Savable> defVal) throws IOException;
    /**
     * Writes a map from ints to savables. A value equal to {@code defVal} may be omitted.
     *
     * @param map value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void writeIntSavableMap(IntMap<? extends Savable> map, String name, IntMap<? extends Savable> defVal) throws IOException;

    // NIO BUFFERS
    // float buffer

    /**
     * Writes a float buffer. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(FloatBuffer value, String name, FloatBuffer defVal) throws IOException;


    // int buffer

    /**
     * Writes an int buffer. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(IntBuffer value, String name, IntBuffer defVal) throws IOException;


    // byte buffer

    /**
     * Writes a byte buffer. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(ByteBuffer value, String name, ByteBuffer defVal) throws IOException;


    // short buffer

    /**
     * Writes a short buffer. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(ShortBuffer value, String name, ShortBuffer defVal) throws IOException;


    // enums

    /**
     * Writes an enum constant. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    void write(Enum value, String name, Enum defVal) throws IOException;
    /**
     * Writes an array of enum constants. A value equal to {@code defVal} may be omitted.
     *
     * @param value value to write
     * @param name field name
     * @param defVal default value
     * @throws IOException if writing fails
     */
    default void write(Enum[] value, String name, Enum[] defVal) throws IOException {
        if (Arrays.equals(value, defVal)) {
            write((int[])null, name, null);
        }
        int[] ordinals = new int[value.length];
        for (int i = 0; i < ordinals.length; i++) {
            ordinals[i] = value[i].ordinal();
        }
        write(ordinals, name, null);
    }

}