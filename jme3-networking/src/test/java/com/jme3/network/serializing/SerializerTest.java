/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.network.serializing;

import java.io.IOException;
import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

public class SerializerTest {

    public static class StubSerializer extends Serializer {
        @Override
        public <T> T readObject(ByteBuffer data, Class<T> c) throws IOException {
            return null;
        }

        @Override
        public void writeObject(ByteBuffer buffer, Object object) throws IOException {
        }
    }

    public static class MessageA {
    }

    public static class MessageB {
    }

    @Test
    public void testReRegisteringSameClassDoesNotDuplicateRegistrations() {
        // Simulate repeated Server.start() cycles re-registering the
        // same classes: the registrations list must not grow.
        SerializerRegistration first = Serializer.registerClassForId(
                (short) -1000, MessageA.class, new StubSerializer());
        int sizeAfterFirst = Serializer.getSerializerRegistrations().size();

        SerializerRegistration again = null;
        for (int i = 0; i < 20; i++) {
            again = Serializer.registerClassForId(
                    (short) -1000, MessageA.class, new StubSerializer());
            Serializer.registerClassForId(
                    (short) -1001, MessageB.class, new StubSerializer());
        }

        // Only MessageB was added once; the repeats added nothing.
        assertEquals(sizeAfterFirst + 1,
                Serializer.getSerializerRegistrations().size());
        assertEquals(first.getId(), again.getId());
        assertSame(again, Serializer.getExactSerializerRegistration(MessageA.class));
    }
}
