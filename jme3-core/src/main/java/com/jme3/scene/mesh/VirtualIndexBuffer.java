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

import com.jme3.vulkan.mesh.IndexType;
import com.jme3.vulkan.pipeline.Topology;

/**
 * IndexBuffer implementation that generates vertex indices sequentially
 * based on a specific mesh {@link Topology}.
 * The generated indices are as if the mesh has the given topology
 * but contains no index buffer, thus this implementation will
 * return the indices if the index buffer was there and contained sequential
 * triangles.
 * Example:
 * <ul>
 * <li>{@link Topology#TriangleList}: 0, 1, 2 | 3, 4, 5 | 6, 7, 8 | ...</li>
 * <li>{@link Topology#TriangleStrip}: 0, 1, 2 | 2, 1, 3 | 2, 3, 4 | ...</li>
 * <li>{@link Topology#TriangleFan}: 0, 1, 2 | 0, 2, 3 | 0, 3, 4 | ...</li>
 * </ul>
 * A virtual index buffer has no backing buffer and cannot be written to.
 *
 * @author Kirill Vainer
 */
public class VirtualIndexBuffer extends IndexBuffer {

    protected int numVerts = 0;
    protected int numIndices = 0;
    protected final Topology topology;

    /**
     * @param numVerts number of vertices
     * @param topology topology of the vertices
     * @throws UnsupportedOperationException if {@code topology} is an adjacency or patch topology
     */
    public VirtualIndexBuffer(int numVerts, Topology topology) {
        // reported as the largest type, since no buffer constrains it
        super(IndexType.UInt32, null);
        this.numVerts = numVerts;
        this.topology = topology;
        switch (topology) {
            case PointList:
            case LineList:
            case TriangleList:
                numIndices = numVerts;
                break;
            case LineLoop:
                numIndices = numVerts * 2;
                break;
            case LineStrip:
                numIndices = (numVerts - 1) * 2;
                break;
            case TriangleFan:
            case TriangleStrip:
                numIndices = (numVerts - 2) * 3;
                break;
            default:
                throw new UnsupportedOperationException("Unsupported topology: " + topology);
        }
        // too few vertices for a single strip or fan primitive
        numIndices = Math.max(numIndices, 0);
    }

    @Override
    public int get(int i) {
        switch (topology) {
            case TriangleList:
            case LineList:
            case PointList:
                return i;
            case LineStrip:
                return (i + 1) / 2;
            case LineLoop:
                return (i == (numIndices - 1)) ? 0 : ((i + 1) / 2);
            case TriangleStrip: {
                int triIndex = i / 3;
                int vertIndex = i % 3;
                boolean isBack = (i / 3) % 2 == 1;
                if (!isBack) {
                    return triIndex + vertIndex;
                }
                switch (vertIndex) {
                    case 0:
                        return triIndex + 1;
                    case 1:
                        return triIndex;
                    case 2:
                        return triIndex + 2;
                    default:
                        throw new AssertionError();
                }
            }
            case TriangleFan: {
                int vertIndex = i % 3;
                if (vertIndex == 0) {
                    return 0;
                } else {
                    return (i / 3) + vertIndex;
                }
            }
            default:
                throw new UnsupportedOperationException();
        }
    }

    @Override
    public IndexBuffer put(int i, int value) {
        throw new UnsupportedOperationException("Does not represent index buffer");
    }

    @Override
    public IndexBuffer put(int value) {
        throw new UnsupportedOperationException("Does not represent index buffer");
    }

    @Override
    public int size() {
        return numIndices;
    }

    /**
     * @return the topology the indices are generated for
     */
    public Topology getTopology() {
        return topology;
    }

}
