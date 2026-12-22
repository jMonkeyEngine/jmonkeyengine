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
import java.util.ArrayList;

/**
 * Writes the named fields of a {@link Savable}. Each method skips the field
 * when the value equals the default.
 *
 * @author Joshua Slack
 */
public interface OutputCapsule {

    void write(byte[] value, String name, byte[] defVal) throws IOException;

    void write(short value, String name, short defVal) throws IOException;
    void write(short[] value, String name, short[] defVal) throws IOException;

    void write(int value, String name, int defVal) throws IOException;
    void write(int[] value, String name, int[] defVal) throws IOException;

    void write(float value, String name, float defVal) throws IOException;
    void write(float[] value, String name, float[] defVal) throws IOException;

    void write(boolean value, String name, boolean defVal) throws IOException;

    void write(String value, String name, String defVal) throws IOException;
    void write(String[] value, String name, String[] defVal) throws IOException;

    void write(Savable object, String name, Savable defVal) throws IOException;
    void write(Savable[] objects, String name, Savable[] defVal) throws IOException;

    void writeSavableArrayList(ArrayList array, String name, ArrayList defVal) throws IOException;
    void writeByteBufferArrayList(ArrayList<ByteBuffer> array, String name, ArrayList<ByteBuffer> defVal) throws IOException;

    /**
     * Writes an enum by its {@link Enum#name() name}. Nothing is written when
     * {@code value} is the default or null.
     */
    default void write(Enum value, String name, Enum defVal) throws IOException {
        if (value != defVal && value != null) {
            write(value.name(), name, null);
        }
    }

}
