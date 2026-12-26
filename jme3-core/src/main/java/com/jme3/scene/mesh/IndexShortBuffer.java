/*
 * Copyright (c) 2009-2020 jMonkeyEngine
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
package com.jme3.scene.mesh;

import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.mesh.IndexType;

/**
 * IndexBuffer implementation for unsigned short indices.
 * 
 * @author lex
 */
public class IndexShortBuffer extends IndexBuffer {

    /**
     * Instantiate an IndexBuffer using the specified buffer.
     *
     * @param buffer a pre-existing buffer (not null, alias created)
     */
    public IndexShortBuffer(GpuBuffer buffer) {
        super(IndexType.UInt16, buffer);
    }

    @Override
    public int get(int i) {
        return data().getShort(i * Short.BYTES) & 0x0000FFFF;
    }

    @Override
    public IndexShortBuffer put(int i, int value) {
        assert value >= 0 && value <= 0xFFFF
                : "IndexBuffer was created with elements too small for value="
                + value;

        data().putShort(i * Short.BYTES, (short) value);
        return this;
    }

    @Override
    public IndexShortBuffer put(int value) {
        super.put(value);
        return this;
    }

}
