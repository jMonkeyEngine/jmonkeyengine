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

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;

/**
 * Reads the named fields of a {@link Savable}. Each method returns the
 * default when the field was not written.
 *
 * @author Joshua Slack
 */
public interface InputCapsule {

    int getSavableVersion(Class<? extends Savable> clazz);

    byte[] readByteArray(String name, byte[] defVal) throws IOException;

    short readShort(String name, short defVal) throws IOException;
    short[] readShortArray(String name, short[] defVal) throws IOException;

    int readInt(String name, int defVal) throws IOException;
    int[] readIntArray(String name, int[] defVal) throws IOException;

    float readFloat(String name, float defVal) throws IOException;
    float[] readFloatArray(String name, float[] defVal) throws IOException;

    boolean readBoolean(String name, boolean defVal) throws IOException;

    String readString(String name, String defVal) throws IOException;
    String[] readStringArray(String name, String[] defVal) throws IOException;

    Savable readSavable(String name, Savable defVal) throws IOException;
    Savable[] readSavableArray(String name, Savable[] defVal) throws IOException;

    ArrayList readSavableArrayList(String name, ArrayList defVal) throws IOException;
    ArrayList<ByteBuffer> readByteBufferArrayList(String name, ArrayList<ByteBuffer> defVal) throws IOException;

    /**
     * Reads a float buffer. No {@link OutputCapsule} method writes one any
     * more; this remains so older files can still be read.
     */
    FloatBuffer readFloatBuffer(String name, FloatBuffer defVal) throws IOException;

    /**
     * Reads an enum written by {@link OutputCapsule#write(Enum, String, Enum)}.
     */
    default <T extends Enum<T>> T readEnum(String name, Class<T> enumType, T defVal) throws IOException {
        String value = readString(name, defVal != null ? defVal.name() : null);
        return value != null ? Enum.valueOf(enumType, value) : null;
    }

}
