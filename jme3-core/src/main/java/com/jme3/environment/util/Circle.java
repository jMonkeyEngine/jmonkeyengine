 /*
  * Copyright (c) 2009-2025 jMonkeyEngine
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
package com.jme3.environment.util;

 import com.jme3.math.FastMath;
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
 * <p>A `Circle` is a 2D mesh representing a circular outline (wireframe).
 * It's defined by a specified number of radial samples, which determine its smoothness.</p>
 *
 * <p>The circle is centered at (0,0,0) in its local coordinate space, lies in the XY plane, and
 * has a radius of 1.0. Texture coordinates alternate between 0 and 1 from vertex to vertex, so
 * a shader may dash the outline with them.</p>
 *
 * @author capdevon
 */
public class Circle extends BasicMesh {

    /**
     * Default number of segments approximating the circle.
     */
    public static final int DEFAULT_RADIAL_SAMPLES = 256;

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final int radialSamples;

    /**
     * Creates a new `Circle` mesh of {@value #DEFAULT_RADIAL_SAMPLES} segments.
     *
     * @param allocator allocates the vertex and index buffers
     */
    public Circle(MemoryAllocator allocator) {
        this(allocator, DEFAULT_RADIAL_SAMPLES);
    }

    /**
     * Creates a new `Circle` mesh.
     *
     * @param allocator allocates the vertex and index buffers
     * @param radialSamples number of segments approximating the circle (at least 3)
     */
    public Circle(MemoryAllocator allocator, int radialSamples) {
        if (radialSamples < 3) {
            throw new IllegalArgumentException("A circle needs at least 3 radial samples: " + radialSamples);
        }
        this.radialSamples = radialSamples;
        int numVertices = radialSamples + 1;
        StructList<Vertex> vertices = MeshBuffers.createVertices(allocator, new Vertex(), numVertices);
        float angleStep = FastMath.TWO_PI / radialSamples;
        Vector3f pos = new Vector3f();
        Vector2f tex = new Vector2f();
        for (int i = 0; i < numVertices; i++) {
            float angle = angleStep * i;
            Vertex v = vertices.index(i);
            v.position.getField().set(pos.set(FastMath.cos(angle), FastMath.sin(angle), 0f));
            float t = i % 2f;
            v.texCoord.getField().set(tex.set(t, t));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        addVertexBuffer(vertices);

        // each segment joins a vertex to the next
        int[] indices = new int[radialSamples * 2];
        for (int i = 0; i < radialSamples; i++) {
            indices[i * 2] = i;
            indices[i * 2 + 1] = i + 1;
        }
        setIndexBuffer(MeshBuffers.createIndices(allocator, indices));
        setTopology(Topology.LineList);
        updateBound();
    }

    /**
     * Returns the number of radial samples.
     *
     * @return the number of segments approximating the circle
     */
    public int getRadialSamples() {
        return radialSamples;
    }

}
