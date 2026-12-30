/*
 * Copyright (c) 2016-2021 jMonkeyEngine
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
package com.jme3.util;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.mesh.Mesh;
import com.jme3.util.struct.*;
import com.jme3.memory.MemoryAllocator;
import com.jme3.commands.Commands;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.MeshBuffers;
import com.jme3.mesh.VertexAttr;
import com.jme3.pipeline.Topology;

/**
 * Created by Nehon on 03/10/2016.
 */
public class TangentUtils {

    private static class LineVertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<ColorField> color = add(new VertexAttr<>(CommonAttributes.color, new ColorField()));
    }

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private TangentUtils() {
    }

    /**
     * Copies the mesh's tangents to its bind pose tangents, if it has both, and bind pose
     * positions.
     *
     * @param mesh the mesh to update (not null)
     */
    public static void generateBindPoseTangentsIfNecessary(Mesh mesh){
        if (mesh.containsVertexAttribute(CommonAttributes.bindPosition)
                && mesh.containsVertexAttribute(CommonAttributes.tangent)
                && mesh.containsVertexAttribute(CommonAttributes.bindTangent)) {
            ValueArray<Vector4f> tangents = mesh.getVertexAttribute(CommonAttributes.tangent).values();
            ValueArray<Vector4f> bindTangents = mesh.getVertexAttribute(CommonAttributes.bindTangent).values();
            Vector4f tangent = new Vector4f();
            for (int i = 0, n = tangents.length(); i < n; i++) {
                bindTangents.set(i, tangents.get(i, tangent));
            }
            try (Commands.Session session = Commands.acquire()) {
                bindTangents.getStructArray().getBuffer().flushCache(session.get());
            }
        }
    }

    /**
     * Creates a debug line mesh showing tangents, binormals and normals, or only normals if the
     * mesh has no tangents.
     *
     * @param allocator allocates the line mesh
     * @param mesh mesh to visualize
     * @param scale length of the lines
     * @return line mesh
     */
    public static Mesh genTbnLines(MemoryAllocator allocator, Mesh mesh, float scale) {
        if (!mesh.containsVertexAttribute(CommonAttributes.tangent)) {
            return genNormalLines(allocator, mesh, scale);
        } else {
            return genTangentLines(allocator, mesh, scale);
        }
    }

    /**
     * Creates a debug line mesh showing normals.
     *
     * @param allocator allocates the line mesh
     * @param mesh mesh to visualize
     * @param scale length of the lines
     * @return line mesh
     */
    public static Mesh genNormalLines(MemoryAllocator allocator, Mesh mesh, float scale) {
        FieldArray<? extends ValueField<Vector3f>> positions = mesh.getPosition();
        FieldArray<? extends ValueField<Vector3f>> normals = mesh.getVertexAttribute(CommonAttributes.normal);

        ColorRGBA originColor = ColorRGBA.White;
        ColorRGBA normalColor = ColorRGBA.Blue;

        int vertexCount = positions.length();
        StructList<LineVertex> lineVertices = MeshBuffers.createVertices(allocator, new LineVertex(), vertexCount * 2);

        Vector3f origin = new Vector3f();
        Vector3f point = new Vector3f();

        for (int i = 0; i < vertexCount; i++) {
            positions.index(i).get(origin);
            normals.index(i).get(point);

            int index = i * 2;

            setLineVertex(lineVertices, index, origin, originColor);

            point.multLocal(scale);
            point.addLocal(origin);
            setLineVertex(lineVertices, index + 1, point, normalColor);
        }
        try (Commands.Session session = Commands.acquire()) {
            lineVertices.getBuffer().flushCache(session.get());
        }

        BasicMesh lineMesh = new BasicMesh();
        lineMesh.setTopology(Topology.LineList);
        lineMesh.addVertexBuffer(lineVertices);
        lineMesh.updateBound();
        return lineMesh;
    }

    /**
     * Creates a debug line mesh showing tangents, binormals and normals.
     *
     * @param allocator allocates the line mesh
     * @param mesh mesh to visualize
     * @param scale length of the lines
     * @return line mesh
     */
    public static Mesh genTangentLines(MemoryAllocator allocator, Mesh mesh, float scale) {
        FieldArray<? extends ValueField<Vector3f>> positions = mesh.getPosition();
        FieldArray<? extends ValueField<Vector3f>> normals = mesh.getVertexAttribute(CommonAttributes.normal);
        FieldArray<? extends ValueField<Vector4f>> tangents = mesh.getVertexAttribute(CommonAttributes.tangent);

        ColorRGBA originColor = ColorRGBA.White;
        ColorRGBA tangentColor = ColorRGBA.Red;
        ColorRGBA binormalColor = ColorRGBA.Green;
        ColorRGBA normalColor = ColorRGBA.Blue;

        int vertexCount = positions.length();
        StructList<LineVertex> lineVertices = MeshBuffers.createVertices(allocator, new LineVertex(), vertexCount * 4);
        int[] lineIndex = new int[vertexCount * 6];

        Vector3f origin = new Vector3f();
        Vector3f point = new Vector3f();
        Vector3f tangent = new Vector3f();
        Vector3f normal = new Vector3f();
        Vector4f tangent4 = new Vector4f();

        for (int i = 0; i < vertexCount; i++) {
            positions.index(i).get(origin);
            normals.index(i).get(normal);
            tangents.index(i).get(tangent4);
            tangent.set(tangent4.x, tangent4.y, tangent4.z);
            float tangentW = tangent4.w;

            int index = i * 4;

            int id = i * 6;
            lineIndex[id] = index;
            lineIndex[id + 1] = index + 1;
            lineIndex[id + 2] = index;
            lineIndex[id + 3] = index + 2;
            lineIndex[id + 4] = index;
            lineIndex[id + 5] = index + 3;

            setLineVertex(lineVertices, index, origin, originColor);

            point.set(tangent);
            point.multLocal(scale);
            point.addLocal(origin);
            setLineVertex(lineVertices, index + 1, point, tangentColor);

            // wvBinormal = cross(wvNormal, wvTangent) * -inTangent.w
            normal.cross(tangent, point);
            point.multLocal(-tangentW);
            point.normalizeLocal();

            point.multLocal(scale);
            point.addLocal(origin);
            setLineVertex(lineVertices, index + 2, point, binormalColor);

            point.set(normal);
            point.multLocal(scale);
            point.addLocal(origin);
            setLineVertex(lineVertices, index + 3, point, normalColor);
        }
        try (Commands.Session session = Commands.acquire()) {
            lineVertices.getBuffer().flushCache(session.get());
        }

        BasicMesh lineMesh = new BasicMesh();
        lineMesh.setTopology(Topology.LineList);
        lineMesh.addVertexBuffer(lineVertices);
        lineMesh.setIndexBuffer(MeshBuffers.createIndices(allocator, lineIndex));
        lineMesh.updateBound();
        return lineMesh;
    }

    private static void setLineVertex(StructList<LineVertex> vertices, int index, Vector3f position, ColorRGBA color) {
        LineVertex vertex = vertices.index(index);
        vertex.position.getField().set(position);
        vertex.color.getField().set(color);
    }
}
