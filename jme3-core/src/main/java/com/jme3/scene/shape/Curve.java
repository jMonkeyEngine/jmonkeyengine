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
package com.jme3.scene.shape;

import com.jme3.math.Spline;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.mesh.BasicMesh;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.MeshBuffers;
import com.jme3.vulkan.mesh.VertexAttr;
import com.jme3.vulkan.pipeline.Topology;

import java.util.ArrayList;
import java.util.List;

/**
 * A
 * <code>Curve</code> is a visual, line-based representation of a {@link Spline}.
 * The underlying Spline will be sampled N times, where N is the number of
 * segments as specified in the constructor. Each segment will represent one
 * line in the generated mesh.
 *
 * @author Nehon
 */
public class Curve extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    private final Spline spline;

    /**
     * Create a curve mesh. Use a CatmullRom spline model that does not cycle.
     *
     * @param allocator allocates the curve's vertex and index buffers
     * @param controlPoints the control points to use to create this curve
     * @param nbSubSegments the number of subsegments between the control points
     */
    public Curve(MemoryAllocator allocator, Vector3f[] controlPoints, int nbSubSegments) {
        this(allocator, new Spline(Spline.SplineType.CatmullRom, controlPoints, 10, false), nbSubSegments);
    }

    /**
     * Create a curve mesh from a Spline
     *
     * @param allocator allocates the curve's vertex and index buffers
     * @param spline the spline to use
     * @param nbSubSegments the number of subsegments between the control points
     */
    public Curve(MemoryAllocator allocator, Spline spline, int nbSubSegments) {
        this.spline = spline;
        List<Vector3f> points;
        switch (spline.getType()) {
            case CatmullRom:
                points = sampleCatmullRom(nbSubSegments);
                break;
            case Bezier:
                points = sampleBezier(nbSubSegments);
                break;
            case Nurb:
                points = sampleNurb(nbSubSegments);
                break;
            case Linear:
            default:
                points = new ArrayList<>(spline.getControlPoints());
                break;
        }

        // each consecutive pair of points is one line
        StructList<Vertex> vertices = MeshBuffers.createVertices(allocator, new Vertex(), points.size());
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);
        for (int i = 0; i < points.size(); i++) {
            vertices.index(i).position.getField().set(points.get(i));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        if (points.size() > 1) {
            int[] indices = new int[(points.size() - 1) * 2];
            for (int i = 0, n = 0; i < points.size() - 1; i++) {
                indices[n++] = i;
                indices[n++] = i + 1;
            }
            setIndexBuffer(MeshBuffers.createIndices(allocator, indices));
        }
        updateBound();
    }

    private List<Vector3f> sampleCatmullRom(int nbSubSegments) {
        List<Vector3f> controlPoints = spline.getControlPoints();
        List<Vector3f> points = new ArrayList<>((controlPoints.size() - 1) * nbSubSegments + 1);
        for (int i = 0; i < controlPoints.size(); i++) {
            points.add(controlPoints.get(i));
            if (i < controlPoints.size() - 1) {
                for (int j = 1; j < nbSubSegments; j++) {
                    points.add(spline.interpolate((float) j / nbSubSegments, i, new Vector3f()));
                }
            }
        }
        return points;
    }

    /**
     * Samples the Bezier path for this curve.
     *
     * @param nbSubSegments amount of subsegments between position control
     * points
     */
    private List<Vector3f> sampleBezier(int nbSubSegments) {
        if (nbSubSegments == 0) {
            nbSubSegments = 1;
        }
        int centerPointsAmount = (spline.getControlPoints().size() + 2) / 3;
        List<Vector3f> controlPoints = spline.getControlPoints();
        List<Vector3f> points = new ArrayList<>((centerPointsAmount - 1) * nbSubSegments + 1);
        int currentControlPoint = 0;
        for (int i = 0; i < centerPointsAmount - 1; ++i) {
            points.add(controlPoints.get(currentControlPoint));
            for (int j = 1; j < nbSubSegments; ++j) {
                points.add(spline.interpolate((float) j / nbSubSegments, currentControlPoint, new Vector3f()));
            }
            currentControlPoint += 3;
        }
        points.add(controlPoints.get(currentControlPoint));
        return points;
    }

    /**
     * Samples the Nurb path for this curve.
     *
     * @param nbSubSegments amount of subsegments between position control
     * points
     */
    private List<Vector3f> sampleNurb(int nbSubSegments) {
        List<Vector3f> points = new ArrayList<>();
        if (spline.getControlPoints() != null && spline.getControlPoints().size() > 0) {
            if (nbSubSegments == 0) {
                nbSubSegments = spline.getControlPoints().size() + 1;
            } else {
                nbSubSegments = spline.getControlPoints().size() * nbSubSegments + 1;
            }
            float minKnot = spline.getMinNurbKnot();
            float maxKnot = spline.getMaxNurbKnot();
            float deltaU = (maxKnot - minKnot) / nbSubSegments;

            float u = minKnot;
            for (int i = 0; i <= nbSubSegments; i++) {
                points.add(spline.interpolate(u, 0, new Vector3f()));
                u += deltaU;
            }
        }
        return points;
    }

    /**
     * This method returns the length of the curve.
     *
     * @return the length of the curve
     */
    public float getLength() {
        return spline.getTotalLength();
    }

}
