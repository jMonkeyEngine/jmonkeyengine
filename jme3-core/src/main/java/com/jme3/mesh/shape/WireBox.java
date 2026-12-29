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
package com.jme3.mesh.shape;

import com.jme3.math.Vector3f;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.memory.MemoryAllocator;
import com.jme3.commands.Commands;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.MeshBuffers;
import com.jme3.mesh.VertexAttr;
import com.jme3.pipeline.Topology;

/**
 * The edges of a box, centered at the origin, as lines.
 */
public class WireBox extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    private final StructList<Vertex> vertices;

    /**
     * Creates a wire box with half extents of 1.
     *
     * @param allocator allocates the box's buffers
     */
    public WireBox(MemoryAllocator allocator) {
        this(allocator, 1, 1, 1);
    }

    /**
     * Creates a wire box.
     *
     * @param allocator allocates the box's buffers
     * @param xExt half extent along x
     * @param yExt half extent along y
     * @param zExt half extent along z
     */
    public WireBox(MemoryAllocator allocator, float xExt, float yExt, float zExt) {
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), 8);
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);
        setIndexBuffer(MeshBuffers.createIndices(allocator,
                0, 1,
                1, 2,
                2, 3,
                3, 0,

                4, 5,
                5, 6,
                6, 7,
                7, 4,

                0, 4,
                1, 5,
                2, 6,
                3, 7));
        updatePositions(xExt, yExt, zExt);
    }

    /**
     * Moves the vertices to new half extents.
     *
     * @param xExt half extent along x
     * @param yExt half extent along y
     * @param zExt half extent along z
     */
    public void updatePositions(float xExt, float yExt, float zExt) {
        float[] p = {
            -xExt, -yExt,  zExt,
             xExt, -yExt,  zExt,
             xExt,  yExt,  zExt,
            -xExt,  yExt,  zExt,

            -xExt, -yExt, -zExt,
             xExt, -yExt, -zExt,
             xExt,  yExt, -zExt,
            -xExt,  yExt, -zExt,
        };
        Vector3f tmp = new Vector3f();
        for (int i = 0; i < 8; i++) {
            vertices.index(i).position.getField().set(tmp.set(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        updateBound();
    }

}
