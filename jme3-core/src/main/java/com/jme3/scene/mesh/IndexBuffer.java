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
package com.jme3.scene.mesh;

import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.mesh.IndexType;

/**
 * <code>IndexBuffer</code> is an abstraction for integer index buffers,
 * it is used to retrieve indices without knowing in which format they 
 * are stored (ubyte, ushort or uint).
 * <p>
 * Indices are read from and written to the host cache of the backing {@link GpuBuffer}.
 * Writes reach the device once the buffer's {@link GpuBuffer#flushCache(com.jme3.vulkan.commands.CommandBuffer) cache is flushed}.
 * Relative {@link #get()} and {@link #put(int)} use a position owned by this index buffer,
 * counted in indices, so they do not disturb the position of the buffer's cache.
 *
 * @author lex
 */
public abstract class IndexBuffer {

    private final IndexType type;
    private final GpuBuffer buffer;
    private int position = 0;

    /**
     * @param type type each index is packed as
     * @param buffer buffer holding the indices, or null if there is no underlying buffer
     */
    public IndexBuffer(IndexType type, GpuBuffer buffer) {
        this.buffer = buffer;
        this.type = type;
    }

    /**
     * Sets the position of relative {@link #get()} and {@link #put(int)} to zero.
     */
    public void rewind() {
        position = 0;
    }

    /**
     * @return the number of indices after the position (&ge;0)
     */
    public int remaining() {
        return size() - position;
    }

    /**
     * Returns the vertex index for the current position, then increments the position.
     *
     * @return the index
     */
    public int get() {
        return get(position++);
    }

    /**
     * Returns the vertex index for the given index in the index buffer.
     * 
     * @param i The index inside the index buffer
     * @return the index
     */
    public abstract int get(int i);
    
    /**
     * Absolute put method.
     * 
     * <p>Puts the vertex index at the index buffer's index.
     * Implementations may throw an {@link UnsupportedOperationException}
     * if modifying the IndexBuffer is not supported (e.g. virtual index
     * buffers).</p>
     * 
     * @param i The buffer index
     * @param value The vertex index
     * @return This buffer
     */
    public abstract IndexBuffer put(int i, int value);
    
    /**
     * Relative put method.
     * 
     * <p>Puts the vertex index at the current position, then increments the
     * position. Implementations may throw an 
     * {@link UnsupportedOperationException} if modifying the IndexBuffer is not
     * supported (e.g. virtual index buffers).</p>
     * 
     * @param value The vertex index
     * @return This buffer
     */
    public IndexBuffer put(int value) {
        put(position, value);
        position++;
        return this;
    }
    
    /**
     * Returns the size of the index buffer: how many indices the backing buffer has room for.
     * 
     * @return the size of the index buffer.
     */
    public int size() {
        return buffer.capacity() / type.getBytes();
    }

    /**
     * Equivalent to {@link #size()}.
     *
     * @return index count
     */
    public int getIndexCount() {
        return size();
    }
    
    /**
     * Returns the buffer backing this index buffer. Implementations may return null if
     * there's no underlying buffer.
     * 
     * @return the backing buffer
     */
    public GpuBuffer getBuffer() {
        return buffer;
    }

    /**
     * Gets the type each index in {@link #getBuffer()} is packed as.
     *
     * @return index type
     */
    public IndexType getIndexType() {
        return type;
    }

    /**
     * Returns the format of the data stored in this buffer.
     *
     * @return an enum value
     * @deprecated use {@link #getIndexType()}
     */
    @Deprecated
    public IndexType getFormat() {
        return getIndexType();
    }

    /**
     * Gets the host cache of the backing buffer, through which indices are read and written.
     *
     * @return host cache of {@link #getBuffer()}
     */
    protected DataBuffer data() {
        return buffer.cache();
    }

    /**
     * Creates an index buffer of the subclass matching {@code type}.
     *
     * @param type type each index is packed as
     * @param buffer buffer holding the indices
     * @return new index buffer viewing {@code buffer}
     */
    public static IndexBuffer create(IndexType type, GpuBuffer buffer) {
        switch (type) {
            case UInt8: return new IndexByteBuffer(buffer);
            case UInt16: return new IndexShortBuffer(buffer);
            case UInt32: return new IndexIntBuffer(buffer);
            default: throw new UnsupportedOperationException("Unsupported index type: " + type);
        }
    }

}
