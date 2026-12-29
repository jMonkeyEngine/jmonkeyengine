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
package com.jme3.mesh.shape;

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

/**
 * An ordinary (single holed) torus.
 * <p>
 * The center is by default the origin.
 * 
 * @author Mark Powell
 * @version $Revision: 4131 $, $Date: 2009-03-19 16:15:28 -0400 (Thu, 19 Mar 2009) $
 */
public class Torus extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;

    private int circleSamples;

    private int radialSamples;
    /**
     * minor radius of the torus
     */
    private float innerRadius;
    /**
     * major radius of the torus
     */
    private float outerRadius;

    /**
     * Constructs a new Torus. Center is the origin, but the Torus may be
     * transformed.
     * 
     * @param allocator allocates the torus's vertex and index buffers
     * @param circleSamples
     *            The number of samples along the circles.
     * @param radialSamples
     *            The number of samples along the radial.
     * @param innerRadius minor radius of the torus
     * @param outerRadius major radius of the torus
     */
    public Torus(MemoryAllocator allocator, int circleSamples, int radialSamples,
            float innerRadius, float outerRadius) {
        this.allocator = allocator;
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), (circleSamples + 1) * (radialSamples + 1));
        addVertexBuffer(vertices);
        updateGeometry(circleSamples, radialSamples, innerRadius, outerRadius);
    }

    /**
     * Returns the circle samples.
     *
     * @return circle samples
     */
    public int getCircleSamples() {
        return circleSamples;
    }

    /**
     * Returns the inner radius.
     *
     * @return inner radius
     */
    public float getInnerRadius() {
        return innerRadius;
    }

    /**
     * Returns the outer radius.
     *
     * @return outer radius
     */
    public float getOuterRadius() {
        return outerRadius;
    }

    /**
     * Returns the radial samples.
     *
     * @return radial samples
     */
    public int getRadialSamples() {
        return radialSamples;
    }

    private void setGeometryData() {
        // allocate vertices
        int vertCount = (circleSamples + 1) * (radialSamples + 1);
        float[] pos = new float[vertCount * 3];
        float[] norm = new float[vertCount * 3];
        float[] tex = new float[vertCount * 2];

        // generate geometry
        float inverseCircleSamples = 1.0f / circleSamples;
        float inverseRadialSamples = 1.0f / radialSamples;
        int i = 0;
        // generate the cylinder itself
        Vector3f radialAxis = new Vector3f(), torusMiddle = new Vector3f(), tempNormal = new Vector3f();
        for (int circleCount = 0; circleCount < circleSamples; circleCount++) {
            // compute center point on torus circle at specified angle
            float circleFraction = circleCount * inverseCircleSamples;
            float theta = FastMath.TWO_PI * circleFraction;
            float cosTheta = FastMath.cos(theta);
            float sinTheta = FastMath.sin(theta);
            radialAxis.set(cosTheta, sinTheta, 0);
            radialAxis.mult(outerRadius, torusMiddle);

            // compute slice vertices with duplication at end point
            int iSave = i;
            for (int radialCount = 0; radialCount < radialSamples; radialCount++) {
                float radialFraction = radialCount * inverseRadialSamples;
                // in [0,1)
                float phi = FastMath.TWO_PI * radialFraction;
                float cosPhi = FastMath.cos(phi);
                float sinPhi = FastMath.sin(phi);
                tempNormal.set(radialAxis).multLocal(cosPhi);
                tempNormal.z += sinPhi;
                put3(norm, i, tempNormal);

                tempNormal.multLocal(innerRadius).addLocal(torusMiddle);
                put3(pos, i, tempNormal);

                tex[i * 2] = radialFraction;
                tex[i * 2 + 1] = circleFraction;
                i++;
            }

            System.arraycopy(pos, iSave * 3, pos, i * 3, 3);
            System.arraycopy(norm, iSave * 3, norm, i * 3, 3);

            tex[i * 2] = 1.0f;
            tex[i * 2 + 1] = circleFraction;

            i++;
        }

        // duplicate the cylinder ends to form a torus
        for (int iR = 0; iR <= radialSamples; iR++, i++) {
            System.arraycopy(pos, iR * 3, pos, i * 3, 3);
            System.arraycopy(norm, iR * 3, norm, i * 3, 3);
            tex[i * 2] = tex[iR * 2];
            tex[i * 2 + 1] = 1.0f;
        }

        // the old contents are discarded, so growing doesn't need to copy them
        vertices.clear();
        vertices.ensureLength(vertCount);
        Vector3f v3 = new Vector3f();
        Vector2f v2 = new Vector2f();
        for (int j = 0; j < vertCount; j++) {
            Vertex v = vertices.index(j);
            v.position.getField().set(v3.set(pos[j * 3], pos[j * 3 + 1], pos[j * 3 + 2]));
            v.normal.getField().set(v3.set(norm[j * 3], norm[j * 3 + 1], norm[j * 3 + 2]));
            v.texCoord.getField().set(v2.set(tex[j * 2], tex[j * 2 + 1]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
    }

    private static void put3(float[] array, int vertex, Vector3f v) {
        array[vertex * 3] = v.x;
        array[vertex * 3 + 1] = v.y;
        array[vertex * 3 + 2] = v.z;
    }

    private void setIndexData() {
        // allocate connectivity
        int triCount = 2 * circleSamples * radialSamples;
        int[] indices = new int[3 * triCount];

        // generate connectivity
        int connectionStart = 0;
        int n = 0;
        for (int circleCount = 0; circleCount < circleSamples; circleCount++) {
            int i0 = connectionStart;
            int i1 = i0 + 1;
            connectionStart += radialSamples + 1;
            int i2 = connectionStart;
            int i3 = i2 + 1;
            for (int i = 0; i < radialSamples; i++) {
                indices[n++] = i0++;
                indices[n++] = i2;
                indices[n++] = i1;
                indices[n++] = i1++;
                indices[n++] = i2++;
                indices[n++] = i3++;
            }
        }
        MeshBuffers.replaceIndices(this, allocator, indices);
    }

    /**
     * Rebuilds this torus based on a new set of parameters.
     * 
     * @param circleSamples the number of samples along the circles.
     * @param radialSamples the number of samples along the radial.
     * @param innerRadius minor radius of the torus
     * @param outerRadius major radius of the torus
     */
    public void updateGeometry(int circleSamples, int radialSamples, float innerRadius, float outerRadius) {
        this.circleSamples = circleSamples;
        this.radialSamples = radialSamples;
        this.innerRadius = innerRadius;
        this.outerRadius = outerRadius;
        setGeometryData();
        setIndexData();
        updateBound();
    }

}
