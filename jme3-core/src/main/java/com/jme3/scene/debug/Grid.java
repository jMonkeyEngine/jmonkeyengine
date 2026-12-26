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
package com.jme3.scene.debug;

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

/**
 * Simple grid shape.
 *
 * @author Kirill Vainer
 */
public class Grid extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    /**
     * Creates a grid debug shape.
     *
     * @param allocator allocates the grid's vertex and index buffers
     * @param xLines number of lines parallel to the X axis
     * @param yLines number of lines parallel to the Y axis
     * @param lineDist the separation between consecutive lines (in world units)
     */
    public Grid(MemoryAllocator allocator, int xLines, int yLines, float lineDist) {
        int lineCount = xLines + yLines;
        StructList<Vertex> vertices = MeshBuffers.createVertices(allocator, new Vertex(), lineCount * 2);
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);

        float xLineLen = (yLines - 1) * lineDist;
        float yLineLen = (xLines - 1) * lineDist;
        Vector3f tmp = new Vector3f();
        int curIndex = 0;

        // add lines along X
        for (int i = 0; i < xLines; i++) {
            float y = i * lineDist;
            vertices.index(curIndex).position.getField().set(tmp.set(0, 0, y));
            curIndex++;
            vertices.index(curIndex).position.getField().set(tmp.set(xLineLen, 0, y));
            curIndex++;
        }
        // add lines along Y
        for (int i = 0; i < yLines; i++) {
            float x = i * lineDist;
            vertices.index(curIndex).position.getField().set(tmp.set(x, 0, 0));
            curIndex++;
            vertices.index(curIndex).position.getField().set(tmp.set(x, 0, yLineLen));
            curIndex++;
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        int[] indices = new int[lineCount * 2];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i;
        }
        setIndexBuffer(MeshBuffers.createIndices(allocator, indices));
        updateBound();
    }

}
