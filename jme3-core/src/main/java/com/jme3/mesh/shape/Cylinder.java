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
// $Id: Cylinder.java 4131 2009-03-19 20:15:28Z blaine.dev $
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
 * A simple cylinder, defined by its height and radius.
 * (Ported to jME3)
 *
 * @author Mark Powell
 * @version $Revision: 4131 $, $Date: 2009-03-19 16:15:28 -0400 (Thu, 19 Mar 2009) $
 */
public class Cylinder extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;

    private int axisSamples;

    private int radialSamples;

    private float radius;
    private float radius2;

    private float height;
    private boolean closed;
    private boolean inverted;

    /**
     * Creates a Cylinder. By default, its center is the origin. More
     * samples create a better looking cylinder, at the cost
     * of more vertex data.
     *
     * @param allocator
     *            Allocates the cylinder's vertex and index buffers.
     * @param axisSamples
     *            Number of triangle samples along the axis.
     * @param radialSamples
     *            Number of triangle samples along the radial.
     * @param radius
     *            The radius of the cylinder.
     * @param height
     *            The cylinder's height.
     */
    public Cylinder(MemoryAllocator allocator, int axisSamples, int radialSamples,
            float radius, float height) {
        this(allocator, axisSamples, radialSamples, radius, height, false);
    }

    /**
     * Creates a Cylinder. By default, its center is the origin. More
     * samples create a better looking cylinder, at the cost
     * of more vertex data. <br>
     * If the cylinder is closed, the texture is split into axisSamples parts:
     * the topmost and bottommost parts are used for top and bottom of the cylinder,
     * and the rest of the texture is used for the cylinder wall. The middle of the top is
     * mapped to texture coordinates (0.5, 1), bottom to (0.5, 0). Thus, it requires
     *
     * @param allocator
     *            Allocates the cylinder's vertex and index buffers.
     * @param axisSamples
     *            Number of triangle samples along the axis.
     * @param radialSamples
     *            Number of triangle samples along the radial.
     * @param radius
     *            The radius of the cylinder.
     * @param height
     *            The cylinder's height.
     * @param closed
     *            true to create a cylinder with top and bottom surface
     */
    public Cylinder(MemoryAllocator allocator, int axisSamples, int radialSamples,
            float radius, float height, boolean closed) {
        this(allocator, axisSamples, radialSamples, radius, height, closed, false);
    }

    /**
     * Creates a new Cylinder. By default, its center is the origin. More
     * samples create a better looking cylinder, at the cost
     * of more vertex data. <br>
     * If the cylinder is closed, the texture is split into axisSamples parts:
     * the topmost and bottommost parts are used for top and bottom of the cylinder,
     * and the rest of the texture is used for the cylinder wall. The middle of the top is
     * mapped to texture coordinates (0.5, 1), bottom to (0.5, 0). Thus, it requires
     *
     * @param allocator Allocates the cylinder's vertex and index buffers.
     * @param axisSamples The number of vertices samples along the axis. It is equal to the number of segments + 1; so
     * that, for instance, 4 samples mean the cylinder will be made of 3 segments.
     * @param radialSamples The number of triangle samples along the radius. For instance, 4 means that the sides of the
     * cylinder are made of 4 rectangles, and the top and bottom are made of 4 triangles.
     * @param radius
     *            The radius of the cylinder.
     * @param height
     *            The cylinder's height.
     * @param closed
     *            true to create a cylinder with top and bottom surface
     * @param inverted
     *            true to create a cylinder that is meant to be viewed from the
     *            interior.
     */
    public Cylinder(MemoryAllocator allocator, int axisSamples, int radialSamples,
            float radius, float height, boolean closed, boolean inverted) {
        this(allocator, axisSamples, radialSamples, radius, radius, height, closed, inverted);
    }

    /**
     * Creates a cylinder whose ends may have different radii.
     *
     * @param allocator allocates the cylinder's buffers
     * @param axisSamples number of samples along the axis
     * @param radialSamples number of samples around the axis
     * @param radius radius of the first end
     * @param radius2 radius of the second end
     * @param height height
     * @param closed true to add end caps
     * @param inverted true to face the inside
     */
    public Cylinder(MemoryAllocator allocator, int axisSamples, int radialSamples,
            float radius, float radius2, float height, boolean closed, boolean inverted) {
        this.allocator = allocator;
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), vertexCount(axisSamples, radialSamples, closed));
        addVertexBuffer(vertices);
        updateGeometry(axisSamples, radialSamples, radius, radius2, height, closed, inverted);
    }

    /**
     * Returns the number of samples along the axis.
     *
     * @return the number of samples along the cylinder axis
     */
    public int getAxisSamples() {
        return axisSamples;
    }

    /**
     * Returns the height.
     *
     * @return Returns the height.
     */
    public float getHeight() {
        return height;
    }

    /**
     * Returns the number of samples around the axis.
     *
     * @return number of samples around cylinder
     */
    public int getRadialSamples() {
        return radialSamples;
    }

    /**
     * Returns the radius.
     *
     * @return Returns the radius.
     */
    public float getRadius() {
        return radius;
    }

    /**
     * Returns the radius2.
     *
     * @return radius2
     */
    public float getRadius2() {
        return radius2;
    }

    /**
     * Tests whether the ends are capped.
     *
     * @return true if end caps are used.
     */
    public boolean isClosed() {
        return closed;
    }

    /**
     * Tests whether the cylinder faces the inside.
     *
     * @return true if normals and uvs are created for interior use
     */
    public boolean isInverted() {
        return inverted;
    }

    /**
     * Rebuilds the cylinder based on a new set of parameters.
     *
     * @param axisSamples The number of vertices samples along the axis.
     *     It is equal to the number of segments + 1; so
     *     that, for instance, 4 samples mean the cylinder will be made of 3 segments.
     * @param radialSamples The number of triangle samples along the radius.
     *     For instance, 4 means that the sides of the
     *     cylinder are made of 4 rectangles, and the top and bottom are made of 4 triangles.
     * @param topRadius the radius of the top of the cylinder.
     * @param bottomRadius the radius of the bottom of the cylinder.
     * @param height the cylinder's height.
     * @param closed should the cylinder have top and bottom surfaces.
     * @param inverted is the cylinder is meant to be viewed from the inside.
     */
    public void updateGeometry(int axisSamples, int radialSamples,
            float topRadius, float bottomRadius, float height, boolean closed, boolean inverted) {
        // Ensure there's at least two axis samples and 3 radial samples, and positive dimensions.
        if (axisSamples < 2 || radialSamples < 3 || topRadius <= 0 || bottomRadius <= 0 || height <= 0) {
            throw new IllegalArgumentException("Cylinders must have at least 2 axis samples and 3 radial samples, and positive dimensions.");
        }

        this.axisSamples = axisSamples;
        this.radialSamples = radialSamples;
        this.radius = bottomRadius;
        this.radius2 = topRadius;
        this.height = height;
        this.closed = closed;
        this.inverted = inverted;

        int verticesCount = vertexCount(axisSamples, radialSamples, closed);

        // Compute the points along a unit circle:
        float[][] circlePoints = new float[radialSamples+1][2];
        for (int circlePoint = 0; circlePoint < radialSamples; circlePoint++) {
            float angle = FastMath.TWO_PI / radialSamples * circlePoint;
            circlePoints[circlePoint][0] = FastMath.cos(angle);
            circlePoints[circlePoint][1] = FastMath.sin(angle);
        }
        // Add a point to close the texture around the side of the cylinder.
        circlePoints[radialSamples][0] = circlePoints[0][0];
        circlePoints[radialSamples][1] = circlePoints[0][1];

        // Calculate normals.
        //
        // A---------B
        //  \        |
        //   \       |
        //    \      |
        //     D-----C
        //
        // Let be B and C the top and bottom points of the axis, and A and D the top and bottom edges.
        // The normal in A and D is simply orthogonal to AD, which means we can get it once per sample.
        //
        Vector3f[] circleNormals = new Vector3f[radialSamples+1];
        for (int circlePoint = 0; circlePoint < radialSamples+1; circlePoint++) {
            // The normal is the orthogonal to the side, which can be got without trigonometry.
            // The edge direction is oriented so that it goes up by Height, and out by the radius difference; let's use
            // those values in reverse order.
            Vector3f normal = new Vector3f(height * circlePoints[circlePoint][0],
                    height * circlePoints[circlePoint][1],
                    bottomRadius - topRadius);
            circleNormals[circlePoint] = normal.normalizeLocal();
        }

        // the old contents are discarded, so growing doesn't need to copy them
        vertices.clear();
        vertices.ensureLength(verticesCount);
        Vector3f pos = new Vector3f();
        Vector3f norm = new Vector3f();
        Vector2f tex = new Vector2f();
        int i = 0;
        for (int axisSample = 0; axisSample < axisSamples; axisSample++) {
            float currentHeight = -height / 2 + height * axisSample / (axisSamples - 1);
            float currentRadius = bottomRadius + (topRadius - bottomRadius) * axisSample / (axisSamples - 1);

            for (int circlePoint = 0; circlePoint < radialSamples + 1; circlePoint++) {
                // Texture
                // The X is the angular position of the point.
                // Depending on whether there is a cap, the Y is either the height scaled to [0,1], or the radii of
                // the cap count as well.
                float texY;
                if (closed) {
                    texY = (bottomRadius + height / 2 + currentHeight) / (bottomRadius + height + topRadius);
                } else {
                    texY = height / 2 + currentHeight;
                }
                // Position, by multiplying the position on a unit circle with the current radius.
                putVertex(i++, pos.set(circlePoints[circlePoint][0] * currentRadius, circlePoints[circlePoint][1] * currentRadius, currentHeight),
                        norm.set(circleNormals[circlePoint]), tex.set((float)circlePoint / radialSamples, texY), inverted);
            }
        }
        // fill in top and bottom caps if closed
        if (closed) {
            // Bottom
            for (int circlePoint = 0; circlePoint < radialSamples + 1; circlePoint++) {
                putVertex(i++, pos.set(circlePoints[circlePoint][0] * bottomRadius, circlePoints[circlePoint][1] * bottomRadius, -height/2),
                        norm.set(0, 0, -1), tex.set((float)circlePoint / radialSamples, bottomRadius / (bottomRadius + height + topRadius)), inverted);
            }
            // Top
            for (int circlePoint = 0; circlePoint < radialSamples + 1; circlePoint++) {
                putVertex(i++, pos.set(circlePoints[circlePoint][0] * topRadius, circlePoints[circlePoint][1] * topRadius, height/2),
                        norm.set(0, 0, 1), tex.set((float)circlePoint / radialSamples, (bottomRadius + height) / (bottomRadius + height + topRadius)), inverted);
            }

            // Add the centers of the caps.
            putVertex(i++, pos.set(0, 0, -height/2), norm.set(0, 0, -1), tex.set(0.5f, 0f), inverted);
            putVertex(i, pos.set(0, 0, height/2), norm.set(0, 0, 1), tex.set(0.5f, 1f), inverted);
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        // Add the triangles indexes: two per side rectangle, plus one per radial sample, twice,
        // to form the caps.
        int[] indices = new int[(axisSamples - 1) * radialSamples * 6 + (closed ? radialSamples * 6 : 0)];
        int n = 0;
        for (int axisSample = 0; axisSample < axisSamples - 1; axisSample++) {
            for (int circlePoint = 0; circlePoint < radialSamples; circlePoint++) {
                indices[n++] = axisSample * (radialSamples + 1) + circlePoint;
                indices[n++] = axisSample * (radialSamples + 1) + circlePoint + 1;
                indices[n++] = (axisSample + 1) * (radialSamples + 1) + circlePoint;
                indices[n++] = (axisSample + 1) * (radialSamples + 1) + circlePoint;
                indices[n++] = axisSample * (radialSamples + 1) + circlePoint + 1;
                indices[n++] = (axisSample + 1) * (radialSamples + 1) + circlePoint + 1;
            }
        }
        // Add caps if needed.
        if (closed) {
            int bottomCapIndex = verticesCount - 2;
            int topCapIndex = verticesCount - 1;
            int bottomRowOffset = (axisSamples) * (radialSamples + 1);
            int topRowOffset = (axisSamples+1) * (radialSamples + 1);
            for (int circlePoint = 0; circlePoint < radialSamples; circlePoint++) {
                indices[n++] = bottomRowOffset + circlePoint + 1;
                indices[n++] = bottomRowOffset + circlePoint;
                indices[n++] = bottomCapIndex;
                indices[n++] = topRowOffset + circlePoint;
                indices[n++] = topRowOffset + circlePoint + 1;
                indices[n++] = topCapIndex;
            }
        }
        // reversing the indices reverses the winding of every triangle
        if (inverted) for (int j = 0; j < indices.length / 2; j++) {
            int temp = indices[j];
            indices[j] = indices[indices.length - 1 - j];
            indices[indices.length - 1 - j] = temp;
        }
        MeshBuffers.replaceIndices(this, allocator, indices);

        updateBound();
    }

    private void putVertex(int index, Vector3f position, Vector3f normal, Vector2f texCoord, boolean inverted) {
        Vertex v = vertices.index(index);
        v.position.getField().set(position);
        v.normal.getField().set(inverted ? normal.negateLocal() : normal);
        v.texCoord.getField().set(texCoord);
    }

    /**
     * Vertices: one per radial sample plus one duplicate for texture closing around the sides,
     * and if there are caps, two additional rims and two summits.
     */
    private static int vertexCount(int axisSamples, int radialSamples, boolean closed) {
        int count = axisSamples * (radialSamples + 1);
        if (closed) {
            count += 2 + 2 * (radialSamples + 1);
        }
        return count;
    }

}
