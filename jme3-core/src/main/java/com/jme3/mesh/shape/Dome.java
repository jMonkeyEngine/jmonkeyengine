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
// $Id: Dome.java 4131 2009-03-19 20:15:28Z blaine.dev $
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
 * A hemisphere.
 *
 * @author Peter Andersson
 * @author Joshua Slack (Original sphere code that was adapted)
 * @version $Revision: 4131 $, $Date: 2009-03-19 16:15:28 -0400 (Thu, 19 Mar 2009) $
 */
public class Dome extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;

    private int planes;
    private int radialSamples;
    /** The radius of the dome */
    private float radius;
    /** The center of the dome */
    private Vector3f center;
    private boolean insideView = true;

    /**
     * Constructs a dome for use as a SkyDome. The SkyDome is centered at the origin
     * and only visible from the inside.
     * @param allocator
     *            Allocates the dome's vertex and index buffers.
     * @param planes
     *            The number of planes along the Z-axis. Must be &gt;= 2.
     *            Influences how round the arch of the dome is.
     * @param radialSamples
     *            The number of samples along the radial.
     *            Influences how round the base of the dome is.
     * @param radius
     *            Radius of the dome.
     * @see #Dome(MemoryAllocator, com.jme3.math.Vector3f, int, int, float)
     */
    public Dome(MemoryAllocator allocator, int planes, int radialSamples, float radius) {
        this(allocator, new Vector3f(0, 0, 0), planes, radialSamples, radius);
    }

    /**
     * Constructs a dome visible from the inside, e.g. for use as a SkyDome.
     * All geometry data buffers are updated automatically. <br>
     * For a cone, set planes=2. For a pyramid, set radialSamples=4 and planes=2.
     * Increasing planes and radialSamples increase the quality of the dome.
     *
     * @param allocator
     *            Allocates the dome's vertex and index buffers.
     * @param center
     *            Center of the dome.
     * @param planes
     *            The number of planes along the Z-axis. Must be &gt;= 2.
     *            Influences how round the arch of the dome is.
     * @param radialSamples
     *            The number of samples along the radial.
     *            Influences how round the base of the dome is.
     * @param radius
     *            The radius of the dome.
     */
    public Dome(MemoryAllocator allocator, Vector3f center, int planes, int radialSamples,
            float radius) {
        this(allocator, center, planes, radialSamples, radius, true);
    }

    /**
     * Constructs a dome. Use this constructor for half-sphere, pyramids, or cones.
     * All geometry data buffers are updated automatically. <br>
     * For a cone, set planes=2. For a pyramid, set radialSamples=4 and planes=2.
     * Setting higher values for planes and radialSamples increases
     * the quality of the half-sphere.
     *
     * @param allocator
     *            Allocates the dome's vertex and index buffers.
     * @param center
     *            Center of the dome.
     * @param planes
     *            The number of planes along the Z-axis. Must be &gt;= 2.
     *            Influences how round the arch of the dome is.
     * @param radialSamples
     *            The number of samples along the radial.
     *            Influences how round the base of the dome is.
     * @param radius
     *            The radius of the dome.
     * @param insideView
     *            If true, the dome is only visible from the inside, like a SkyDome.
     *            If false, the dome is only visible from the outside.
     */
    public Dome(MemoryAllocator allocator, Vector3f center, int planes, int radialSamples,
            float radius, boolean insideView) {
        this.allocator = allocator;
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), vertexCount(planes, radialSamples));
        addVertexBuffer(vertices);
        updateGeometry(center, planes, radialSamples, radius, insideView);
    }

    /**
     * Returns the center.
     *
     * @return center
     */
    public Vector3f getCenter() {
        return center;
    }

    /**
     * Get the number of planar segments along the z-axis of the dome.
     *
     * @return the count
     */
    public int getPlanes() {
        return planes;
    }

    /**
     * Get the number of samples radially around the main axis of the dome.
     *
     * @return the count
     */
    public int getRadialSamples() {
        return radialSamples;
    }

    /**
     * Get the radius of the dome.
     *
     * @return the radius (in mesh units)
     */
    public float getRadius() {
        return radius;
    }

    /**
     * Are the triangles connected in such a way as to present a view out from the dome or not.
     *
     * @return true if visible from inside, false if visible from outside
     */
    public boolean isInsideView() {
        return insideView;
    }

    /**
     * Rebuilds the dome with a new set of parameters.
     *
     * @param center the new center of the dome.
     * @param planes the number of planes along the Z-axis.
     * @param radialSamples the new number of radial samples of the dome.
     * @param radius the new radius of the dome.
     * @param insideView should the dome be set up to be viewed from the inside looking out.
     */
    public void updateGeometry(Vector3f center, int planes,
            int radialSamples, float radius, boolean insideView) {
        this.insideView = insideView;
        this.center = center != null ? center : new Vector3f(0, 0, 0);
        this.planes = planes;
        this.radialSamples = radialSamples;
        this.radius = radius;
        center = this.center;

        // one extra vertex in each radial gets the correct texture coordinates
        int vertCount = vertexCount(planes, radialSamples);

        // generate geometry
        float fInvRS = 1.0f / radialSamples;
        float fYFactor = 1.0f / (planes - 1);

        // Generate points on the unit circle to be used in computing the mesh
        // points on a dome slice.
        float[] afSin = new float[(radialSamples)];
        float[] afCos = new float[(radialSamples)];
        for (int iR = 0; iR < radialSamples; iR++) {
            float fAngle = FastMath.TWO_PI * fInvRS * iR;
            afCos[iR] = FastMath.cos(fAngle);
            afSin[iR] = FastMath.sin(fAngle);
        }

        // the old contents are discarded, so growing doesn't need to copy them
        vertices.clear();
        vertices.ensureLength(vertCount);
        Vector3f pos = new Vector3f();
        Vector3f norm = new Vector3f();
        Vector2f tex = new Vector2f();

        // generate the dome itself
        int i = 0;
        for (int iY = 0; iY < (planes - 1); iY++) {
            float fYFraction = fYFactor * iY; // in (0,1)
            float fY = radius * fYFraction;

            // compute radius of slice
            float fSliceRadius = FastMath.sqrt(FastMath.abs(radius * radius - fY * fY));

            // compute slice vertices, the first of which is repeated at the end with the texture closed
            int first = i;
            for (int iR = 0; iR < radialSamples; iR++) {
                float fRadialFraction = iR * fInvRS; // in [0,1)
                pos.set(afCos[iR] * fSliceRadius, fY, afSin[iR] * fSliceRadius);
                norm.set(pos).normalizeLocal();
                if (insideView) {
                    norm.negateLocal();
                }
                putVertex(i++, pos.addLocal(center), norm, tex.set(fRadialFraction, fYFraction));
            }
            Vertex v = vertices.index(first);
            putVertex(i++, v.position.getField().get(pos), v.normal.getField().get(norm), tex.set(1.0f, fYFraction));
        }

        // pole
        putVertex(i, pos.set(center).addLocal(0f, radius, 0f), norm.set(0, insideView ? -1 : 1, 0), tex.set(0.5f, 1.0f));
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        // allocate connectivity
        int triCount = (planes - 2) * radialSamples * 2 + radialSamples;
        int[] indices = new int[3 * triCount];
        int n = 0;

        // Generate only for middle planes
        for (int plane = 1; plane < (planes - 1); plane++) {
            int bottomPlaneStart = ((plane - 1) * (radialSamples + 1));
            int topPlaneStart = (plane * (radialSamples + 1));
            for (int sample = 0; sample < radialSamples; sample++) {
                if (insideView) {
                    indices[n++] = bottomPlaneStart + sample;
                    indices[n++] = bottomPlaneStart + sample + 1;
                    indices[n++] = topPlaneStart + sample;
                    indices[n++] = bottomPlaneStart + sample + 1;
                    indices[n++] = topPlaneStart + sample + 1;
                    indices[n++] = topPlaneStart + sample;
                } else {
                    indices[n++] = bottomPlaneStart + sample;
                    indices[n++] = topPlaneStart + sample;
                    indices[n++] = bottomPlaneStart + sample + 1;
                    indices[n++] = bottomPlaneStart + sample + 1;
                    indices[n++] = topPlaneStart + sample;
                    indices[n++] = topPlaneStart + sample + 1;
                }
            }
        }
        int bottomPlaneStart = (planes - 2) * (radialSamples + 1);
        for (int samples = 0; samples < radialSamples; samples++) {
            if (insideView) {
                indices[n++] = bottomPlaneStart + samples;
                indices[n++] = bottomPlaneStart + samples + 1;
                indices[n++] = vertCount - 1;
            } else {
                indices[n++] = bottomPlaneStart + samples;
                indices[n++] = vertCount - 1;
                indices[n++] = bottomPlaneStart + samples + 1;
            }
        }
        MeshBuffers.replaceIndices(this, allocator, indices);

        updateBound();
    }

    private void putVertex(int index, Vector3f position, Vector3f normal, Vector2f texCoord) {
        Vertex v = vertices.index(index);
        v.position.getField().set(position);
        v.normal.getField().set(normal);
        v.texCoord.getField().set(texCoord);
    }

    private static int vertexCount(int planes, int radialSamples) {
        return (planes - 1) * (radialSamples + 1) + 1;
    }

}
