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
// $Id: Sphere.java 4163 2009-03-25 01:14:55Z matt.yellen $
package com.jme3.mesh.shape;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.util.TempVars;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.memory.MemoryAllocator;
import com.jme3.commands.Commands;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.MeshBuffers;
import com.jme3.mesh.VertexAttr;

/**
 * <code>Sphere</code> represents a 3D object with all points equidistant
 * from a center point.
 * 
 * @author Joshua Slack
 * @version $Revision: 4163 $, $Date: 2009-03-24 21:14:55 -0400 (Tue, 24 Mar 2009) $
 */
public class Sphere extends BasicMesh {

    /**
     * How texture coordinates are mapped onto the sphere.
     */
    public enum TextureMode {

        /** 
         * Wrap texture radially and along z-axis 
         */
        Original,
        /** 
         * Wrap texture radially, but spherically project along z-axis 
         */
        Projected,
        /** 
         * Apply texture to each pole.  Eliminates polar distortion,
         * but mirrors the texture across the equator 
         */
        Polar
    }
    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;
    /** Number of vertices. */
    protected int vertCount;
    /** Number of triangles. */
    protected int triCount;
    /** Number of samples along the z axis. */
    protected int zSamples;
    /** Number of samples around the z axis. */
    protected int radialSamples;
    /** True to slice the sphere evenly along the z axis. */
    protected boolean useEvenSlices;
    /** True to face the inside. */
    protected boolean interior;
    /** the distance from the center point each point falls on */
    public float radius;
    /** Texture coordinate mapping. */
    protected TextureMode textureMode = TextureMode.Original;

    /**
     * Constructs a sphere. All geometry data buffers are updated automatically.
     * Both zSamples and radialSamples increase the quality of the generated
     * sphere.
     * 
     * @param allocator allocates the sphere's vertex and index buffers
     * @param zSamples
     *            The number of samples along the Z.
     * @param radialSamples
     *            The number of samples along the radial.
     * @param radius
     *            The radius of the sphere.
     */
    public Sphere(MemoryAllocator allocator, int zSamples, int radialSamples, float radius) {
        this(allocator, zSamples, radialSamples, radius, false, false);
    }

    /**
     * Constructs a sphere. Additional arg to evenly space latitudinal slices
     * 
     * @param allocator allocates the sphere's vertex and index buffers
     * @param zSamples
     *            The number of samples along the Z.
     * @param radialSamples
     *            The number of samples along the radial.
     * @param radius
     *            The radius of the sphere.
     * @param useEvenSlices
     *            Slice sphere evenly along the Z axis
     * @param interior
     *            Not yet documented
     */
    public Sphere(MemoryAllocator allocator, int zSamples, int radialSamples, float radius,
            boolean useEvenSlices, boolean interior) {
        this.allocator = allocator;
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), Math.max(zSamples - 2, 0) * (radialSamples + 1) + 2);
        addVertexBuffer(vertices);
        updateGeometry(zSamples, radialSamples, radius, useEvenSlices, interior);
    }

    /**
     * Returns the radial samples.
     *
     * @return radial samples
     */
    public int getRadialSamples() {
        return radialSamples;
    }

    /**
     * Returns the radius.
     *
     * @return radius
     */
    public float getRadius() {
        return radius;
    }

    /**
     * Returns the texture coordinate mapping.
     *
     * @return Returns the textureMode.
     */
    public TextureMode getTextureMode() {
        return textureMode;
    }

    /**
     * Returns the z samples.
     *
     * @return z samples
     */
    public int getZSamples() {
        return zSamples;
    }

    /**
     * builds the vertices based on the radius, radial and zSamples.
     */
    private void setGeometryData() {
        // allocate vertices
        vertCount = (zSamples - 2) * (radialSamples + 1) + 2;

        float[] posBuf = new float[vertCount * 3];
        float[] normBuf = new float[vertCount * 3];
        float[] texBuf = new float[vertCount * 2];

        // generate geometry
        float fInvRS = 1.0f / radialSamples;
        float fZFactor = 2.0f / (zSamples - 1);

        // Generate points on the unit circle to be used in computing the mesh
        // points on a sphere slice.
        float[] afSin = new float[(radialSamples + 1)];
        float[] afCos = new float[(radialSamples + 1)];
        for (int iR = 0; iR < radialSamples; iR++) {
            float fAngle = FastMath.TWO_PI * fInvRS * iR;
            afCos[iR] = FastMath.cos(fAngle);
            afSin[iR] = FastMath.sin(fAngle);
        }
        afSin[radialSamples] = afSin[0];
        afCos[radialSamples] = afCos[0];

        TempVars vars = TempVars.get();
        Vector3f tempVa = vars.vect1;
        Vector3f tempVb = vars.vect2;
        Vector3f tempVc = vars.vect3;

        // generate the sphere itself
        int i = 0;
        for (int iZ = 1; iZ < (zSamples - 1); iZ++) {
            float fAFraction = FastMath.HALF_PI * (-1.0f + fZFactor * iZ); // in (-pi/2, pi/2)
            float fZFraction;
            if (useEvenSlices) {
                fZFraction = -1.0f + fZFactor * iZ; // in (-1, 1)
            } else {
                fZFraction = FastMath.sin(fAFraction); // in (-1,1)
            }
            float fZ = radius * fZFraction;

            // compute center of slice
            Vector3f kSliceCenter = tempVb.set(Vector3f.ZERO);
            kSliceCenter.z += fZ;

            // compute radius of slice
            float fSliceRadius = FastMath.sqrt(FastMath.abs(radius * radius
                    - fZ * fZ));

            // compute slice vertices with duplication at end point
            Vector3f kNormal;
            int iSave = i;
            for (int iR = 0; iR < radialSamples; iR++) {
                float fRadialFraction = iR * fInvRS; // in [0,1)
                Vector3f kRadial = tempVc.set(afCos[iR], afSin[iR], 0);
                kRadial.mult(fSliceRadius, tempVa);
                tempVa.addLocal(kSliceCenter);
                put(posBuf, i, tempVa.x, tempVa.y, tempVa.z);

                kNormal = tempVa;
                kNormal.normalizeLocal();
                if (!interior) // allow interior texture vs. exterior
                {
                    put(normBuf, i, kNormal.x, kNormal.y, kNormal.z);
                } else {
                    put(normBuf, i, -kNormal.x, -kNormal.y, -kNormal.z);
                }

                if (textureMode == TextureMode.Original) {
                    put(texBuf, i, fRadialFraction, 0.5f * (fZFraction + 1.0f));
                } else if (textureMode == TextureMode.Projected) {
                    put(texBuf, i, fRadialFraction,
                            FastMath.INV_PI * (FastMath.HALF_PI + FastMath.asin(fZFraction)));
                } else if (textureMode == TextureMode.Polar) {
                    float r = (FastMath.HALF_PI - FastMath.abs(fAFraction)) / FastMath.PI;
                    float u = r * afCos[iR] + 0.5f;
                    float v = r * afSin[iR] + 0.5f;
                    put(texBuf, i, u, v);
                }

                i++;
            }

            System.arraycopy(posBuf, iSave * 3, posBuf, i * 3, 3);
            System.arraycopy(normBuf, iSave * 3, normBuf, i * 3, 3);

            if (textureMode == TextureMode.Original) {
                put(texBuf, i, 1.0f, 0.5f * (fZFraction + 1.0f));
            } else if (textureMode == TextureMode.Projected) {
                put(texBuf, i, 1.0f, FastMath.INV_PI * (FastMath.HALF_PI + FastMath.asin(fZFraction)));
            } else if (textureMode == TextureMode.Polar) {
                float r = (FastMath.HALF_PI - FastMath.abs(fAFraction)) / FastMath.PI;
                put(texBuf, i, r + 0.5f, 0.5f);
            }

            i++;
        }

        vars.release();

        // south pole
        put(posBuf, i, 0f, 0f, -radius);
        // allow for inner texture orientation later.
        put(normBuf, i, 0, 0, interior ? 1 : -1);
        if (textureMode == TextureMode.Polar) {
            put(texBuf, i, 0.5f, 0.5f);
        } else {
            put(texBuf, i, 0.5f, 0.0f);
        }

        i++;

        // north pole
        put(posBuf, i, 0, 0, radius);
        put(normBuf, i, 0, 0, interior ? -1 : 1);
        if (textureMode == TextureMode.Polar) {
            put(texBuf, i, 0.5f, 0.5f);
        } else {
            put(texBuf, i, 0.5f, 1.0f);
        }

        // the old contents are discarded, so growing doesn't need to copy them
        vertices.clear();
        vertices.ensureLength(vertCount);
        Vector3f v3 = new Vector3f();
        Vector2f v2 = new Vector2f();
        for (int j = 0; j < vertCount; j++) {
            Vertex v = vertices.index(j);
            v.position.getField().set(v3.set(posBuf[j * 3], posBuf[j * 3 + 1], posBuf[j * 3 + 2]));
            v.normal.getField().set(v3.set(normBuf[j * 3], normBuf[j * 3 + 1], normBuf[j * 3 + 2]));
            v.texCoord.getField().set(v2.set(texBuf[j * 2], texBuf[j * 2 + 1]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        updateBound();
    }

    private static void put(float[] array, int vertex, float x, float y, float z) {
        array[vertex * 3] = x;
        array[vertex * 3 + 1] = y;
        array[vertex * 3 + 2] = z;
    }

    private static void put(float[] array, int vertex, float u, float v) {
        array[vertex * 2] = u;
        array[vertex * 2 + 1] = v;
    }

    /**
     * sets the indices for rendering the sphere.
     */
    private void setIndexData() {
        // allocate connectivity
        triCount = 2 * (zSamples - 2) * radialSamples;
        int[] idxBuf = new int[3 * triCount];
        int n = 0;

        // generate connectivity
        for (int iZ = 0, iZStart = 0; iZ < (zSamples - 3); iZ++) {
            int i0 = iZStart;
            int i1 = i0 + 1;
            iZStart += (radialSamples + 1);
            int i2 = iZStart;
            int i3 = i2 + 1;
            for (int i = 0; i < radialSamples; i++) {
                if (!interior) {
                    idxBuf[n++] = i0++;
                    idxBuf[n++] = i1;
                    idxBuf[n++] = i2;
                    idxBuf[n++] = i1++;
                    idxBuf[n++] = i3++;
                    idxBuf[n++] = i2++;
                } else { // inside view
                    idxBuf[n++] = i0++;
                    idxBuf[n++] = i2;
                    idxBuf[n++] = i1;
                    idxBuf[n++] = i1++;
                    idxBuf[n++] = i2++;
                    idxBuf[n++] = i3++;
                }
            }
        }

        // south-pole triangles
        for (int i = 0; i < radialSamples; i++) {
            if (!interior) {
                idxBuf[n++] = i;
                idxBuf[n++] = vertCount - 2;
                idxBuf[n++] = i + 1;
            } else { // inside view
                idxBuf[n++] = i;
                idxBuf[n++] = i + 1;
                idxBuf[n++] = vertCount - 2;
            }
        }

        // north-pole triangles
        int iOffset = (zSamples - 3) * (radialSamples + 1);
        for (int i = 0; i < radialSamples; i++) {
            if (!interior) {
                idxBuf[n++] = i + iOffset;
                idxBuf[n++] = i + 1 + iOffset;
                idxBuf[n++] = vertCount - 1;
            } else { // inside view
                idxBuf[n++] = i + iOffset;
                idxBuf[n++] = vertCount - 1;
                idxBuf[n++] = i + 1 + iOffset;
            }
        }

        MeshBuffers.replaceIndices(this, allocator, idxBuf);
    }

    /**
     * Sets the texture coordinate mapping.
     *
     * @param textureMode
     *            The textureMode to set.
     */
    public void setTextureMode(TextureMode textureMode) {
        this.textureMode = textureMode;
        setGeometryData();
    }

    /**
     * Changes the information of the sphere into the given values.
     * 
     * @param zSamples the number of zSamples of the sphere.
     * @param radialSamples the number of radial samples of the sphere.
     * @param radius the radius of the sphere.
     */
    public void updateGeometry(int zSamples, int radialSamples, float radius) {
        updateGeometry(zSamples, radialSamples, radius, false, false);
    }

    /**
     * Rebuilds the sphere.
     *
     * @param zSamples number of samples along the z axis, at least 3
     * @param radialSamples number of samples around the z axis
     * @param radius radius
     * @param useEvenSlices true to slice evenly along the z axis
     * @param interior true to face the inside
     * @throws IllegalArgumentException if {@code zSamples} is below 3
     */
    public void updateGeometry(int zSamples, int radialSamples, float radius, boolean useEvenSlices, boolean interior) {
        if (zSamples < 3) {
            throw new IllegalArgumentException("zSamples cannot be smaller than 3");
        }
        this.zSamples = zSamples;
        this.radialSamples = radialSamples;
        this.radius = radius;
        this.useEvenSlices = useEvenSlices;
        this.interior = interior;
        setGeometryData();
        setIndexData();
    }

}
