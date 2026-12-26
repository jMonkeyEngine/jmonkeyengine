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
// $Id: Box.java 4131 2009-03-19 20:15:28Z blaine.dev $
package com.jme3.scene.shape;

import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.MeshBuffers;
import com.jme3.vulkan.mesh.VertexAttr;
import com.jme3.vulkan.pipeline.Topology;

/**
 * A box with solid (filled) faces, drawn as a single triangle strip over its
 * eight corners.
 * 
 * @author Mark Powell
 * @version $Revision: 4131 $, $Date: 2009-03-19 16:15:28 -0400 (Thu, 19 Mar 2009) $
 */
public class StripBox extends AbstractBox {

    private static final int VERTICES = 8;

    private static final int[] GEOMETRY_INDICES_DATA = {
        0, 1, 4, 2, 6, 7, 4, 5, 0, 7, 3, 2, 0, 1
    };
    
    private static final float[] GEOMETRY_TEXTURE_DATA = {
        1, 0,
        0, 0,
        0, 1,
        1, 1,
        
        1, 0,
        0, 0,
        1, 1,
        0, 1
    };

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;
    private boolean normalsSet = false;
    
    /**
     * Creates a new box.
     * <p>
     * The box has a center of 0,0,0 and extends in the out from the center by
     * the given amount in <em>each</em> direction. So, for example, a box
     * with extent of 0.5 would be the unit cube.
     *
     * @param allocator allocates the box's vertex and index buffers
     * @param x the size of the box along the x axis, in both directions.
     * @param y the size of the box along the y axis, in both directions.
     * @param z the size of the box along the z axis, in both directions.
     */
    public StripBox(MemoryAllocator allocator, float x, float y, float z) {
        this(allocator);
        updateGeometry(Vector3f.ZERO, x, y, z);
    }

    /**
     * Creates a new box.
     * <p>
     * The box has the given center and extends in the out from the center by
     * the given amount in <em>each</em> direction. So, for example, a box
     * with extent of 0.5 would be the unit cube.
     * 
     * @param allocator allocates the box's vertex and index buffers
     * @param center the center of the box.
     * @param x the size of the box along the x axis, in both directions.
     * @param y the size of the box along the y axis, in both directions.
     * @param z the size of the box along the z axis, in both directions.
     */
    public StripBox(MemoryAllocator allocator, Vector3f center, float x, float y, float z) {
        this(allocator);
        updateGeometry(center, x, y, z);
    }

    /**
     * Constructor instantiates a new <code>Box</code> object.
     * <p>
     * The minimum and maximum point are provided, these two points define the
     * shape and size of the box but not its orientation or position.
     * 
     * @param allocator allocates the box's vertex and index buffers
     * @param min the minimum point that defines the box.
     * @param max the maximum point that defines the box.
     */
    public StripBox(MemoryAllocator allocator, Vector3f min, Vector3f max) {
        this(allocator);
        updateGeometry(min, max);
    }

    private StripBox(MemoryAllocator allocator) {
        this.allocator = allocator;
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), VERTICES);
        addVertexBuffer(vertices);
        setTopology(Topology.TriangleStrip);
    }

    /**
     * Creates a clone of this box, with its own buffers.
     */
    @Override
    public StripBox clone() {
        return new StripBox(allocator, center.clone(), xExtent, yExtent, zExtent);
    }

    @Override
    protected void doUpdateGeometryIndices() {
        // the indices never change, so they are only written once
        if (getIndexBuffer() == null) {
            setIndexBuffer(MeshBuffers.createIndices(allocator, GEOMETRY_INDICES_DATA));
        }
    }

    @Override
    protected void doUpdateGeometryNormals() {
        // the normals point from the center to the corners of the first geometry and are kept after
        if (normalsSet) {
            return;
        }
        Vector3f[] vert = computeVertices();
        for (int i = 0; i < VERTICES; i++) {
            vertices.index(i).normal.getField().set(vert[i].normalizeLocal());
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        normalsSet = true;
    }

    @Override
    protected void doUpdateGeometryTextures() {
        Vector2f texCoord = new Vector2f();
        for (int i = 0; i < VERTICES; i++) {
            vertices.index(i).texCoord.getField().set(texCoord.set(GEOMETRY_TEXTURE_DATA[i * 2], GEOMETRY_TEXTURE_DATA[i * 2 + 1]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
    }

    @Override
    protected void doUpdateGeometryVertices() {
        Vector3f[] v = computeVertices();
        for (int i = 0; i < VERTICES; i++) {
            vertices.index(i).position.getField().set(v[i]);
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
    }

}
