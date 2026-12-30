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
package com.jme3.mesh.shape;

import com.jme3.bounding.BoundingSphere;
import com.jme3.math.FastMath;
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
 * A sphere, centered at the origin, drawn as two great circles and a stack of
 * parallel circles, as lines.
 */
public class WireSphere extends BasicMesh {

    private static final int samples = 30;
    private static final int zSamples = 10;

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    private final StructList<Vertex> vertices;

    /**
     * Creates a wire sphere with a radius of 1.
     *
     * @param allocator allocates the sphere's buffers
     */
    public WireSphere(MemoryAllocator allocator) {
        this(allocator, 1);
    }

    /**
     * Creates a wire sphere.
     *
     * @param allocator allocates the sphere's buffers
     * @param radius radius
     */
    public WireSphere(MemoryAllocator allocator, float radius) {
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), samples * 2 + samples * zSamples);
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);

        // each circle is a closed loop of line segments
        int[] indices = new int[samples * 2 * 2 + zSamples * samples * 2];
        int n = 0;
        int curNum = 0;
        for (int j = 0; j < 2 + zSamples; j++) {
            for (int i = curNum; i < curNum + samples - 1; i++) {
                indices[n++] = i;
                indices[n++] = i + 1;
            }
            indices[n++] = curNum + samples - 1;
            indices[n++] = curNum;
            curNum += samples;
        }
        setIndexBuffer(MeshBuffers.createIndices(allocator, indices));

        updatePositions(radius);
    }

    /**
     * Moves the vertices to a new radius.
     *
     * @param radius radius
     */
    public void updatePositions(float radius) {
        Vector3f tmp = new Vector3f();
        int v = 0;
        /*
         * Update vertex positions for the great circle in the X-Y plane.
         */
        float rate = FastMath.TWO_PI / samples;
        float angle = 0;
        for (int i = 0; i < samples; i++) {
            float x = radius * FastMath.cos(angle);
            float y = radius * FastMath.sin(angle);
            vertices.index(v++).position.getField().set(tmp.set(x, y, 0));
            angle += rate;
        }
        /*
         * Update vertex positions for the great circle in the Y-Z plane.
         */
        angle = 0;
        for (int i = 0; i < samples; i++) {
            float x = radius * FastMath.cos(angle);
            float y = radius * FastMath.sin(angle);
            vertices.index(v++).position.getField().set(tmp.set(0, x, y));
            angle += rate;
        }
        /*
         * Update vertex positions for 'zSamples' parallel circles.
         */
        float zRate = (radius * 2) / zSamples;
        float zHeight = -radius + (zRate / 2f);
        float rb = 1f / zSamples;
        float b = rb / 2f;
        for (int k = 0; k < zSamples; k++) {
            angle = 0;
            float scale = 2f * FastMath.sqrt(b - b * b);
            for (int i = 0; i < samples; i++) {
                float x = radius * FastMath.cos(angle);
                float y = radius * FastMath.sin(angle);
                vertices.index(v++).position.getField().set(tmp.set(x * scale, zHeight, y * scale));
                angle += rate;
            }
            zHeight += zRate;
            b += rb;
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        updateBound();
    }

    /**
     * Create a WireSphere from a BoundingSphere
     *
     * @param bsph BoundingSphere used to create the WireSphere
     */
    public void fromBoundingSphere(BoundingSphere bsph) {
        updatePositions(bsph.getRadius());
    }

}
