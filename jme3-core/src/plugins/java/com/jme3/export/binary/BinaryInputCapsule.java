/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
package com.jme3.export.binary;

import com.jme3.export.InputCapsule;
import com.jme3.export.Savable;
import com.jme3.export.SavableClassUtil;
import com.jme3.util.BufferUtils;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;

/**
 * @author Joshua Slack
 */
final class BinaryInputCapsule implements InputCapsule {

    private final BinaryImporter importer;
    private final BinaryClassObject cObj;
    private final Class savableType;
    private HashMap<Byte, Object> fieldData;

    private int index = 0;

    public BinaryInputCapsule(BinaryImporter importer, Class savableType, BinaryClassObject bco) {
        this.importer = importer;
        this.cObj = bco;
        this.savableType = savableType;
    }

    /**
     * Decodes every field of the capsule. Fields have no length prefix, so a
     * decoder is kept for every type code, including types that
     * {@link com.jme3.export.OutputCapsule} no longer writes, so that older
     * files can still be parsed.
     */
    public void setContent(byte[] content, int start, int limit) throws IOException {
        fieldData = new HashMap<Byte, Object>();
        for (index = start; index < limit;) {
            byte alias = content[index];

            index++;

            BinaryClassField field = cObj.aliasFields.get(alias);
            if (field == null) {
                throw new IOException("Unknown J3O field alias: " + (alias & 0xff));
            }

            Object value;
            switch (field.type) {
                case BinaryClassField.BITSET: value = readBitSet(content); break;
                case BinaryClassField.BOOLEAN: value = readBoolean(content); break;
                case BinaryClassField.BOOLEAN_1D: value = readBooleanArray(content); break;
                case BinaryClassField.BOOLEAN_2D: value = readBooleanArray2D(content); break;
                case BinaryClassField.BYTE: value = readByte(content); break;
                case BinaryClassField.BYTE_1D: value = readByteArray(content); break;
                case BinaryClassField.BYTE_2D: value = readByteArray2D(content); break;
                case BinaryClassField.BYTEBUFFER: value = readByteBuffer(content); break;
                case BinaryClassField.DOUBLE: value = readDouble(content); break;
                case BinaryClassField.DOUBLE_1D: value = readDoubleArray(content); break;
                case BinaryClassField.DOUBLE_2D: value = readDoubleArray2D(content); break;
                case BinaryClassField.FLOAT: value = readFloat(content); break;
                case BinaryClassField.FLOAT_1D: value = readFloatArray(content); break;
                case BinaryClassField.FLOAT_2D: value = readFloatArray2D(content); break;
                case BinaryClassField.FLOATBUFFER: value = readFloatBuffer(content); break;
                case BinaryClassField.FLOATBUFFER_ARRAYLIST: value = readFloatBufferArrayList(content); break;
                case BinaryClassField.BYTEBUFFER_ARRAYLIST: value = readByteBufferArrayList(content); break;
                case BinaryClassField.INT: value = readInt(content); break;
                case BinaryClassField.INT_1D: value = readIntArray(content); break;
                case BinaryClassField.INT_2D: value = readIntArray2D(content); break;
                case BinaryClassField.INTBUFFER: value = readIntBuffer(content); break;
                case BinaryClassField.LONG: value = readLong(content); break;
                case BinaryClassField.LONG_1D: value = readLongArray(content); break;
                case BinaryClassField.LONG_2D: value = readLongArray2D(content); break;
                case BinaryClassField.SAVABLE: value = readSavable(content); break;
                case BinaryClassField.SAVABLE_1D: case BinaryClassField.SAVABLE_ARRAYLIST: value = readSavableArray(content); break;
                case BinaryClassField.SAVABLE_2D: case BinaryClassField.SAVABLE_ARRAYLIST_1D: value = readSavableArray2D(content); break;
                case BinaryClassField.SAVABLE_ARRAYLIST_2D: value = readSavableArray3D(content); break;
                case BinaryClassField.SAVABLE_MAP: value = readSavableMap(content); break;
                case BinaryClassField.STRING_SAVABLE_MAP: value = readStringSavableMap(content); break;
                case BinaryClassField.INT_SAVABLE_MAP: value = readIntSavableMap(content); break;
                case BinaryClassField.SHORT: value = readShort(content); break;
                case BinaryClassField.SHORT_1D: value = readShortArray(content); break;
                case BinaryClassField.SHORT_2D: value = readShortArray2D(content); break;
                case BinaryClassField.SHORTBUFFER: value = readShortBuffer(content); break;
                case BinaryClassField.STRING: value = readString(content); break;
                case BinaryClassField.STRING_1D: value = readStringArray(content); break;
                case BinaryClassField.STRING_2D: value = readStringArray2D(content); break;
                default: throw new IOException("Unknown J3O field type: " + field.type);
            }

            fieldData.put(alias, value);
        }
    }
    
    @Override
    public int getSavableVersion(Class<? extends Savable> desiredClass){
        return SavableClassUtil.getSavedSavableVersion(savableType, desiredClass,
                                            cObj.classHierarchyVersions, importer.getFormatVersion());
    }

    @Override
    public boolean readBoolean(String name, boolean defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (Boolean) fieldData.get(field.alias);
    }

    @Override
    public byte[] readByteArray(String name, byte[] defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (byte[]) fieldData.get(field.alias);
    }

    @SuppressWarnings("unchecked")
    @Override
    public ArrayList<ByteBuffer> readByteBufferArrayList(String name,
            ArrayList<ByteBuffer> defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (ArrayList<ByteBuffer>) fieldData.get(field.alias);
    }

    @Override
    public float readFloat(String name, float defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (Float) fieldData.get(field.alias);
    }

    @Override
    public float[] readFloatArray(String name, float[] defVal)
            throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (float[]) fieldData.get(field.alias);
    }

    @Override
    public FloatBuffer readFloatBuffer(String name, FloatBuffer defVal)
            throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (FloatBuffer) fieldData.get(field.alias);
    }

    @Override
    public int readInt(String name, int defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (Integer) fieldData.get(field.alias);
    }

    @Override
    public int[] readIntArray(String name, int[] defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (int[]) fieldData.get(field.alias);
    }

    @Override
    public Savable readSavable(String name, Savable defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        Object value = fieldData.get(field.alias);
        if (value == null)
            return null;
        else if (value instanceof ID) {
            value = importer.readObject(((ID) value).id);
            fieldData.put(field.alias, value);
            return (Savable) value;
        } else
            return defVal;
    }

    @Override
    public Savable[] readSavableArray(String name, Savable[] defVal)
            throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        Object[] values = (Object[]) fieldData.get(field.alias);
        if (values instanceof ID[]) {
            values = resolveIDs(values);
            fieldData.put(field.alias, values);
            return (Savable[]) values;
        } else
            return defVal;
    }

    private Savable[] resolveIDs(Object[] values) {
        if (values != null) {
            Savable[] savables = new Savable[values.length];
            for (int i = 0; i < values.length; i++) {
                final ID id = (ID) values[i];
                savables[i] = id != null ? importer.readObject(id.id) : null;
            }
            return savables;
        } else {
            return null;
        }
    }

    private ArrayList<Savable> savableArrayListFromArray(Savable[] savables) {
        if(savables == null) {
            return null;
        }
        ArrayList<Savable> arrayList = new ArrayList<>(savables.length);
        Collections.addAll(arrayList, savables);
        return arrayList;
    }

    @Override
    public ArrayList readSavableArrayList(String name, ArrayList defVal)
            throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        Object value = fieldData.get(field.alias);
        if (value instanceof ID[]) {
            // read Savable array and convert to ArrayList
            Savable[] savables = readSavableArray(name, null);
            value = savableArrayListFromArray(savables);
            fieldData.put(field.alias, value);
        }
        return (ArrayList) value;
    }

    @Override
    public short readShort(String name, short defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (Short) fieldData.get(field.alias);
    }

    @Override
    public short[] readShortArray(String name, short[] defVal)
            throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (short[]) fieldData.get(field.alias);
    }

    @Override
    public String readString(String name, String defVal) throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (String) fieldData.get(field.alias);
    }

    @Override
    public String[] readStringArray(String name, String[] defVal)
            throws IOException {
        BinaryClassField field = cObj.nameFields.get(name);
        if (field == null || !fieldData.containsKey(field.alias))
            return defVal;
        return (String[]) fieldData.get(field.alias);
    }

    private int checkedLength(int length) throws IOException {
        if (length == BinaryOutputCapsule.NULL_OBJECT) {
            return length;
        }
        if (length < 0) {
            throw new IOException("Invalid negative J3O length/count: " + length);
        }
        return length;
    }

    private void requireRemaining(byte[] content, int bytes) throws IOException {
        if (bytes < 0 || index + bytes < index || index + bytes > content.length) {
            throw new IOException("Truncated J3O payload at offset " + index);
        }
    }

    private int checkedByteCount(int length, int elementSize, byte[] content) throws IOException {
        checkedLength(length);
        long bytes = (long) length * (long) elementSize;
        if (bytes > Integer.MAX_VALUE) {
            throw new IOException("J3O byte size too large: " + bytes);
        }
        requireRemaining(content, (int) bytes);
        return (int) bytes;
    }

    // byte primitive

    private byte readByte(byte[] content) throws IOException {
        requireRemaining(content, 1);
        byte value = content[index];
        index++;
        return value;
    }

    private byte readByteForBuffer(byte[] content) throws IOException {
        requireRemaining(content, 1);
        byte value = content[index];
        index++;
        return value;
    }

    private byte[] readByteArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        requireRemaining(content, length);
        byte[] value = new byte[length];
        for (int x = 0; x < length; x++)
            value[x] = readByte(content);
        return value;
    }

    private byte[][] readByteArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        byte[][] value = new byte[length][];
        for (int x = 0; x < length; x++)
            value[x] = readByteArray(content);
        return value;
    }

    // int primitive

    private int readIntForBuffer(byte[] content) throws IOException {
        requireRemaining(content, 4);
        int number = ((content[index+3] & 0xFF) << 24)
                   + ((content[index+2] & 0xFF) << 16)
                   + ((content[index+1] & 0xFF) << 8)
                   +  (content[index]   & 0xFF);
        index += 4;
        return number;
    }

    private int readInt(byte[] content) throws IOException {
        byte[] bytes = inflateFrom(content, index);
        index += 1 + bytes.length;
        if (bytes.length > 4) {
            throw new IOException("Invalid J3O int byte length: " + bytes.length);
        }
        bytes = ByteUtils.rightAlignBytes(bytes, 4);
        int value = ByteUtils.convertIntFromBytes(bytes);
        if (value == BinaryOutputCapsule.NULL_OBJECT
                || value == BinaryOutputCapsule.DEFAULT_OBJECT)
            index -= 4;
        return value;
    }

    private int[] readIntArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        requireRemaining(content, length);
        int[] value = new int[length];
        for (int x = 0; x < length; x++)
            value[x] = readInt(content);
        return value;
    }

    private int[][] readIntArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        int[][] value = new int[length][];
        for (int x = 0; x < length; x++)
            value[x] = readIntArray(content);
        return value;
    }

    // float primitive

    private float readFloat(byte[] content) throws IOException {
        requireRemaining(content, 4);
        float value = ByteUtils.convertFloatFromBytes(content, index);
        index += 4;
        return value;
    }

    private float readFloatForBuffer(byte[] content) throws IOException {
        int number = readIntForBuffer(content);
        return Float.intBitsToFloat(number);
    }

    private float[] readFloatArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        checkedByteCount(length, 4, content);
        float[] value = new float[length];
        for (int x = 0; x < length; x++)
            value[x] = readFloat(content);
        return value;
    }

    private float[][] readFloatArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        float[][] value = new float[length][];
        for (int x = 0; x < length; x++)
            value[x] = readFloatArray(content);
        return value;
    }

    // double primitive

    private double readDouble(byte[] content) throws IOException {
        requireRemaining(content, 8);
        double value = ByteUtils.convertDoubleFromBytes(content, index);
        index += 8;
        return value;
    }

    private double[] readDoubleArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        checkedByteCount(length, 8, content);
        double[] value = new double[length];
        for (int x = 0; x < length; x++)
            value[x] = readDouble(content);
        return value;
    }

    private double[][] readDoubleArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        double[][] value = new double[length][];
        for (int x = 0; x < length; x++)
            value[x] = readDoubleArray(content);
        return value;
    }

    // long primitive

    private long readLong(byte[] content) throws IOException {
        byte[] bytes = inflateFrom(content, index);
        index += 1 + bytes.length;
        if (bytes.length > 8) {
            throw new IOException("Invalid J3O long byte length: " + bytes.length);
        }
        bytes = ByteUtils.rightAlignBytes(bytes, 8);
        return ByteUtils.convertLongFromBytes(bytes);
    }

    private long[] readLongArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        requireRemaining(content, length);
        long[] value = new long[length];
        for (int x = 0; x < length; x++)
            value[x] = readLong(content);
        return value;
    }

    private long[][] readLongArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        long[][] value = new long[length][];
        for (int x = 0; x < length; x++)
            value[x] = readLongArray(content);
        return value;
    }

    // short primitive

    private short readShort(byte[] content) throws IOException {
        requireRemaining(content, 2);
        short value = ByteUtils.convertShortFromBytes(content, index);
        index += 2;
        return value;
    }

    private short readShortForBuffer(byte[] content) throws IOException {
        requireRemaining(content, 2);
        short number = (short) ((content[index] & 0xFF)
                             + ((content[index+1] & 0xFF) << 8));
        index += 2;
        return number;
    }

    private short[] readShortArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        checkedByteCount(length, 2, content);
        short[] value = new short[length];
        for (int x = 0; x < length; x++)
            value[x] = readShort(content);
        return value;
    }

    private short[][] readShortArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        short[][] value = new short[length][];
        for (int x = 0; x < length; x++)
            value[x] = readShortArray(content);
        return value;
    }

    // boolean primitive

    private boolean readBoolean(byte[] content) throws IOException {
        requireRemaining(content, 1);
        boolean value = ByteUtils.convertBooleanFromBytes(content, index);
        index += 1;
        return value;
    }

    private boolean[] readBooleanArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        checkedByteCount(length, 1, content);
        boolean[] value = new boolean[length];
        for (int x = 0; x < length; x++)
            value[x] = readBoolean(content);
        return value;
    }

    private boolean[][] readBooleanArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        boolean[][] value = new boolean[length][];
        for (int x = 0; x < length; x++)
            value[x] = readBooleanArray(content);
        return value;
    }

    private String readString(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;

        requireRemaining(content, length);
        byte[] bytes = new byte[length];
        for (int x = 0; x < length; x++) {
            bytes[x] =  content[index++];
        }

        return new String(bytes, StandardCharsets.UTF_8);
    }

    private String[] readStringArray(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        requireRemaining(content, length);
        String[] value = new String[length];
        for (int x = 0; x < length; x++)
            value[x] = readString(content);
        return value;
    }

    private String[][] readStringArray2D(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        String[][] value = new String[length][];
        for (int x = 0; x < length; x++)
            value[x] = readStringArray(content);
        return value;
    }

    // BitSet

    private BitSet readBitSet(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        requireRemaining(content, length);
        BitSet value = new BitSet(length);
        for (int x = 0; x < length; x++)
            value.set(x, readBoolean(content));
        return value;
    }

    // INFLATOR for int and long

    private static byte[] inflateFrom(byte[] contents, int index) throws IOException {
        if (index < 0 || index >= contents.length) {
            throw new IOException("Truncated J3O compressed number at payload offset " + index);
        }
        byte firstByte = contents[index];
        if (firstByte == BinaryOutputCapsule.NULL_OBJECT)
            return ByteUtils.convertToBytes(BinaryOutputCapsule.NULL_OBJECT);
        else if (firstByte == BinaryOutputCapsule.DEFAULT_OBJECT)
            return ByteUtils.convertToBytes(BinaryOutputCapsule.DEFAULT_OBJECT);
        else if (firstByte == 0)
            return new byte[0];
        else {
            int length = firstByte & 0xff;
            if (index + 1 + length < index || index + 1 + length > contents.length) {
                throw new IOException("Truncated J3O compressed number at payload offset " + index);
            }
            byte[] rVal = new byte[length];
            for (int x = 0; x < rVal.length; x++)
                rVal[x] = contents[x + 1 + index];
            return rVal;
        }
    }

    // BinarySavable

    private ID readSavable(byte[] content) throws IOException {
        int id = readInt(content);
        if (id == BinaryOutputCapsule.NULL_OBJECT) {
            return null;
        }

        return new ID(id);
    }

    // BinarySavable array

    private ID[] readSavableArray(byte[] content) throws IOException {
        int elements = checkedLength(readInt(content));
        if (elements == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        requireRemaining(content, elements);
        ID[] rVal = new ID[elements];
        for (int x = 0; x < elements; x++) {
            rVal[x] = readSavable(content);
        }
        return rVal;
    }

    private ID[][] readSavableArray2D(byte[] content) throws IOException {
        int elements = checkedLength(readInt(content));
        if (elements == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        ID[][] rVal = new ID[elements][];
        for (int x = 0; x < elements; x++) {
            rVal[x] = readSavableArray(content);
        }
        return rVal;
    }

    private ID[][][] readSavableArray3D(byte[] content) throws IOException {
        int elements = checkedLength(readInt(content));
        if (elements == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        ID[][][] rVal = new ID[elements][][];
        for (int x = 0; x < elements; x++) {
            rVal[x] = readSavableArray2D(content);
        }
        return rVal;
    }

    // BinarySavable map

    private ID[][] readSavableMap(byte[] content) throws IOException {
        int elements = checkedLength(readInt(content));
        if (elements == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        ID[][] rVal = new ID[elements][];
        for (int x = 0; x < elements; x++) {
            rVal[x] = readSavableArray(content);
        }
        return rVal;
    }

    private StringIDMap readStringSavableMap(byte[] content) throws IOException {
        int elements = checkedLength(readInt(content));
        if (elements == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        String[] keys = readStringArray(content);
        ID[] values = readSavableArray(content);
        StringIDMap rVal = new StringIDMap();
        rVal.keys = keys;
        rVal.values = values;
        return rVal;
    }

    private IntIDMap readIntSavableMap(byte[] content) throws IOException {
        int elements = checkedLength(readInt(content));
        if (elements == BinaryOutputCapsule.NULL_OBJECT)
            return null;
        int[] keys = readIntArray(content);
        ID[] values = readSavableArray(content);
        IntIDMap rVal = new IntIDMap();
        rVal.keys = keys;
        rVal.values = values;
        return rVal;
    }

    // ArrayList<FloatBuffer>

    private ArrayList<FloatBuffer> readFloatBufferArrayList(byte[] content)
            throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT) {
            return null;
        }
        ArrayList<FloatBuffer> rVal = new ArrayList<>(length);
        for (int x = 0; x < length; x++) {
            rVal.add(readFloatBuffer(content));
        }
        return rVal;
    }

    // ArrayList<ByteBuffer>

    private ArrayList<ByteBuffer> readByteBufferArrayList(byte[] content)
            throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT) {
            return null;
        }
        ArrayList<ByteBuffer> rVal = new ArrayList<>(length);
        for (int x = 0; x < length; x++) {
            rVal.add(readByteBuffer(content));
        }
        return rVal;
    }

    // NIO BUFFERS
    // float buffer

    private FloatBuffer readFloatBuffer(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;

        if (BinaryImporter.canUseFastBuffers()){
            int byteCount = checkedByteCount(length, 4, content);
            ByteBuffer value = BufferUtils.createByteBuffer(byteCount);
            value.put(content, index, byteCount).rewind();
            index += byteCount;
            return value.asFloatBuffer();
        }else{
            FloatBuffer value = BufferUtils.createFloatBuffer(length);
            for (int x = 0; x < length; x++) {
                value.put(readFloatForBuffer(content));
            }
            value.rewind();
            return value;
        }
    }

    // int buffer

    private IntBuffer readIntBuffer(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;

        if (BinaryImporter.canUseFastBuffers()){
            int byteCount = checkedByteCount(length, 4, content);
            ByteBuffer value = BufferUtils.createByteBuffer(byteCount);
            value.put(content, index, byteCount).rewind();
            index += byteCount;
            return value.asIntBuffer();
        }else{
            IntBuffer value = BufferUtils.createIntBuffer(length);
            for (int x = 0; x < length; x++) {
                value.put(readIntForBuffer(content));
            }
            value.rewind();
            return value;
        }
    }

    // byte buffer

    private ByteBuffer readByteBuffer(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;

        if (BinaryImporter.canUseFastBuffers()){
            requireRemaining(content, length);
            ByteBuffer value = BufferUtils.createByteBuffer(length);
            value.put(content, index, length).rewind();
            index += length;
            return value;
        }else{
            ByteBuffer value = BufferUtils.createByteBuffer(length);
            for (int x = 0; x < length; x++) {
                value.put(readByteForBuffer(content));
            }
            value.rewind();
            return value;
        }
    }

    // short buffer

    private ShortBuffer readShortBuffer(byte[] content) throws IOException {
        int length = checkedLength(readInt(content));
        if (length == BinaryOutputCapsule.NULL_OBJECT)
            return null;

        if (BinaryImporter.canUseFastBuffers()){
            int byteCount = checkedByteCount(length, 2, content);
            ByteBuffer value = BufferUtils.createByteBuffer(byteCount);
            value.put(content, index, byteCount).rewind();
            index += byteCount;
            return value.asShortBuffer();
        }else{
            ShortBuffer value = BufferUtils.createShortBuffer(length);
            for (int x = 0; x < length; x++) {
                value.put(readShortForBuffer(content));
            }
            value.rewind();
            return value;
        }
    }

    static private class ID {
        public int id;

        public ID(int id) {
            this.id = id;
        }
    }

    static private class StringIDMap {
        public String[] keys;
        public ID[] values;
    }

    static private class IntIDMap {
        public int[] keys;
        public ID[] values;
    }
}
