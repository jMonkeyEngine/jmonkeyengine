/*
 * Copyright (c) 2009-2019 jMonkeyEngine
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

import com.jme3.math.Vector2f;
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
 * A simple line implementation with a start and an end.
 * 
 * @author Brent Owens
 */
public class Line extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final Vector3f start = new Vector3f();
    private final Vector3f end = new Vector3f();
    private final StructList<Vertex> vertices;

    /**
     * Creates a line segment.
     *
     * @param allocator allocates the line's vertex and index buffers
     * @param start the mesh location of the start (not null, unaffected)
     * @param end the mesh location of the end (not null, unaffected)
     */
    public Line(MemoryAllocator allocator, Vector3f start, Vector3f end) {
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), 2);
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);
        Vertex v = vertices.index(0);
        v.normal.getField().set(Vector3f.UNIT_Z);
        v.texCoord.getField().set(new Vector2f(0, 0));
        v = vertices.index(1);
        v.normal.getField().set(Vector3f.UNIT_Z);
        v.texCoord.getField().set(new Vector2f(1, 1));
        setIndexBuffer(MeshBuffers.createIndices(allocator, 0, 1));
        updatePoints(start, end);
    }

    /**
     * Alter the start and end.
     *
     * @param start the desired mesh location of the start (not null,
     * unaffected)
     * @param end the desired mesh location of the end (not null, unaffected)
     */
    public void updatePoints(Vector3f start, Vector3f end) {
        this.start.set(start);
        this.end.set(end);
        vertices.index(0).position.getField().set(start);
        vertices.index(1).position.getField().set(end);
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        updateBound();
    }

    /**
     * Returns the end.
     *
     * @return end
     */
    public Vector3f getEnd() {
        return end;
    }

    /**
     * Returns the start.
     *
     * @return start
     */
    public Vector3f getStart() {
        return start;
    }

}
