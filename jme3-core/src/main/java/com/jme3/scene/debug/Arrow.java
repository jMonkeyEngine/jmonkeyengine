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

import com.jme3.math.Quaternion;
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
 * The <code>Arrow</code> debug shape represents an arrow.
 * An arrow is simply a line going from the original toward an extent
 * and at the tip there will be triangle-like shape.
 * 
 * @author Kirill Vainer
 */
public class Arrow extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    private static final float[] positions = new float[]{
        0, 0, 0,
        0, 0, 1, // tip
        0.05f, 0, 0.9f, // tip right
        -0.05f, 0, 0.9f, // tip left
        0, 0.05f, 0.9f, // tip top
        0, -0.05f, 0.9f, // tip bottom
    };

    private static final int VERTICES = positions.length / 3;

    private final Quaternion tempQuat = new Quaternion();
    private final Vector3f tempVec = new Vector3f();
    private final StructList<Vertex> vertices;

    /**
     * Creates an arrow mesh with the given extent.
     * The arrow will start at the origin (0,0,0) and finish
     * at the given extent.
     * 
     * @param allocator allocates the arrow's vertex and index buffers
     * @param extent Extent of the arrow from origin
     */
    public Arrow(MemoryAllocator allocator, Vector3f extent) {
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), VERTICES);
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);
        // the shaft, then a line from the tip to each of the four barbs
        setIndexBuffer(MeshBuffers.createIndices(allocator, 0, 1, 1, 2, 1, 3, 1, 4, 1, 5));
        setArrowExtent(extent);
    }

    /**
     * Sets the arrow's extent.
     * This will modify the buffers on the mesh.
     * 
     * @param extent the arrow's extent.
     */
    public void setArrowExtent(Vector3f extent) {
        float len = extent.length();

        tempQuat.lookAt(extent, Vector3f.UNIT_Y);
        tempQuat.normalizeLocal();

        for (int i = 0; i < VERTICES; i++) {
            tempVec.set(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2]).multLocal(len);
            vertices.index(i).position.getField().set(tempQuat.mult(tempVec, tempVec));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        updateBound();
    }

}
