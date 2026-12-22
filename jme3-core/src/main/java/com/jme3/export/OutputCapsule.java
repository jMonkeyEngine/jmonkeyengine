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
 * @author Joshua Slack
 */
public interface OutputCapsule {

    // byte primitive

    void write(byte value, String name, byte defVal) throws IOException;
    void write(byte[] value, String name, byte[] defVal) throws IOException;
    void write(byte[][] value, String name, byte[][] defVal) throws IOException;


    // int primitive

    void write(int value, String name, int defVal) throws IOException;
    void write(int[] value, String name, int[] defVal) throws IOException;
    void write(int[][] value, String name, int[][] defVal) throws IOException;


    // float primitive

    void write(float value, String name, float defVal) throws IOException;
    void write(float[] value, String name, float[] defVal) throws IOException;
    void write(float[][] value, String name, float[][] defVal) throws IOException;


    // double primitive

    void write(double value, String name, double defVal) throws IOException;
    void write(double[] value, String name, double[] defVal) throws IOException;
    void write(double[][] value, String name, double[][] defVal) throws IOException;


    // long primitive

    void write(long value, String name, long defVal) throws IOException;
    void write(long[] value, String name, long[] defVal) throws IOException;
    void write(long[][] value, String name, long[][] defVal) throws IOException;


    // short primitive

    void write(short value, String name, short defVal) throws IOException;
    void write(short[] value, String name, short[] defVal) throws IOException;
    void write(short[][] value, String name, short[][] defVal) throws IOException;


    // boolean primitive

    void write(boolean value, String name, boolean defVal) throws IOException;
    void write(boolean[] value, String name, boolean[] defVal) throws IOException;
    void write(boolean[][] value, String name, boolean[][] defVal) throws IOException;


    // String

    void write(String value, String name, String defVal) throws IOException;
    void write(String[] value, String name, String[] defVal) throws IOException;
    void write(String[][] value, String name, String[][] defVal) throws IOException;


    // BitSet

    void write(BitSet value, String name, BitSet defVal) throws IOException;


    // BinarySavable

    void write(Savable object, String name, Savable defVal) throws IOException;
    void write(Savable[] objects, String name, Savable[] defVal) throws IOException;
    void write(Savable[][] objects, String name, Savable[][] defVal) throws IOException;


    // ArrayLists

    void writeSavableArrayList(ArrayList array, String name, ArrayList defVal) throws IOException;
    void writeSavableArrayListArray(ArrayList[] array, String name, ArrayList[] defVal) throws IOException;
    void writeSavableArrayListArray2D(ArrayList[][] array, String name, ArrayList[][] defVal) throws IOException;

    void writeFloatBufferArrayList(ArrayList<FloatBuffer> array, String name, ArrayList<FloatBuffer> defVal) throws IOException;
    void writeByteBufferArrayList(ArrayList<ByteBuffer> array, String name, ArrayList<ByteBuffer> defVal) throws IOException;


    // Maps

    void writeSavableMap(Map<? extends Savable, ? extends Savable> map, String name, Map<? extends Savable, ? extends Savable> defVal) throws IOException;
    void writeStringSavableMap(Map<String, ? extends Savable> map, String name, Map<String, ? extends Savable> defVal) throws IOException;
    void writeIntSavableMap(IntMap<? extends Savable> map, String name, IntMap<? extends Savable> defVal) throws IOException;

    // NIO BUFFERS
    // float buffer

    void write(FloatBuffer value, String name, FloatBuffer defVal) throws IOException;


    // int buffer

    void write(IntBuffer value, String name, IntBuffer defVal) throws IOException;


    // byte buffer

    void write(ByteBuffer value, String name, ByteBuffer defVal) throws IOException;


    // short buffer

    void write(ShortBuffer value, String name, ShortBuffer defVal) throws IOException;


    // enums

    void write(Enum value, String name, Enum defVal) throws IOException;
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