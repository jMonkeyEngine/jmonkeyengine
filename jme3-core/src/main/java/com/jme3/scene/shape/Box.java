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
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.BasicIndexBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.IndexType;
import com.jme3.vulkan.mesh.VertexAttr;

import java.nio.ByteBuffer;

/**
 * A box with solid (filled) faces.
 * <p>
 * Each vertex holds a {@link CommonAttributes#position position}, {@link CommonAttributes#normal normal}
 * and {@link CommonAttributes#texCoord texture coordinate}, interleaved in a single vertex buffer.
 * 
 * @author Mark Powell
 * @version $Revision: 4131 $, $Date: 2009-03-19 16:15:28 -0400 (Thu, 19 Mar 2009) $
 */
public class Box extends AbstractBox {

    private static final int VERTICES = 24;
    
    private static final short[] GEOMETRY_INDICES_DATA = {
         2,  1,  0,  3,  2,  0, // back
         6,  5,  4,  7,  6,  4, // right
        10,  9,  8, 11, 10,  8, // front
        14, 13, 12, 15, 14, 12, // left
        18, 17, 16, 19, 18, 16, // top
        22, 21, 20, 23, 22, 20  // bottom
    };

    private static final float[] GEOMETRY_NORMALS_DATA = {
        0,  0, -1,  0,  0, -1,  0,  0, -1,  0,  0, -1, // back
        1,  0,  0,  1,  0,  0,  1,  0,  0,  1,  0,  0, // right
        0,  0,  1,  0,  0,  1,  0,  0,  1,  0,  0,  1, // front
       -1,  0,  0, -1,  0,  0, -1,  0,  0, -1,  0,  0, // left
        0,  1,  0,  0,  1,  0,  0,  1,  0,  0,  1,  0, // top
        0, -1,  0,  0, -1,  0,  0, -1,  0,  0, -1,  0  // bottom
    };

    private static final float[] GEOMETRY_TEXTURE_DATA = {
        1, 0, 0, 0, 0, 1, 1, 1, // back
        1, 0, 0, 0, 0, 1, 1, 1, // right
        1, 0, 0, 0, 0, 1, 1, 1, // front
        1, 0, 0, 0, 0, 1, 1, 1, // left
        1, 0, 0, 0, 0, 1, 1, 1, // top
        1, 0, 0, 0, 0, 1, 1, 1  // bottom
    };

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;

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
    public Box(MemoryAllocator allocator, float x, float y, float z) {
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
     * @deprecated Due to constant confusion of geometry centers and the center
     * of the box mesh this method has been deprecated.
     * 
     * @param allocator allocates the box's vertex and index buffers
     * @param center the center of the box.
     * @param x the size of the box along the x axis, in both directions.
     * @param y the size of the box along the y axis, in both directions.
     * @param z the size of the box along the z axis, in both directions.
     */
    @Deprecated
    public Box(MemoryAllocator allocator, Vector3f center, float x, float y, float z) {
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
    public Box(MemoryAllocator allocator, Vector3f min, Vector3f max) {
        this(allocator);
        updateGeometry(min, max);
    }

    private Box(MemoryAllocator allocator) {
        this.allocator = allocator;
        vertices = StructArray.listOptimal(new Vertex(), VERTICES,
                bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Vertex));
        vertices.ensureLength(VERTICES);
        addVertexBuffer(vertices);
    }

    /**
     * Creates a clone of this box, with its own buffers.
     */
    @Override
    public Box clone() {
        return new Box(allocator, center.clone(), xExtent, yExtent, zExtent);
    }

    @Override
    protected void doUpdateGeometryIndices() {
        // the indices never change, so they are only written once
        if (getIndexBuffer() != null) {
            return;
        }
        GpuBuffer buf = allocator.createBuffer(BufferType.Dynamic,
                GEOMETRY_INDICES_DATA.length * Short.BYTES, GpuBuffer.Role.Index);
        ByteBuffer bytes = buf.cache().getBytes();
        for (int i = 0; i < GEOMETRY_INDICES_DATA.length; i++) {
            bytes.putShort(i * Short.BYTES, GEOMETRY_INDICES_DATA[i]);
        }
        try (Commands.Session session = Commands.acquire()) {
            buf.flushCache(session.get());
        }
        setIndexBuffer(new BasicIndexBuffer(IndexType.UInt16, buf));
    }

    @Override
    protected void doUpdateGeometryNormals() {
        Vector3f normal = new Vector3f();
        for (int i = 0; i < VERTICES; i++) {
            int j = i * 3;
            vertices.index(i).normal.getField().set(normal.set(GEOMETRY_NORMALS_DATA[j], GEOMETRY_NORMALS_DATA[j + 1], GEOMETRY_NORMALS_DATA[j + 2]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
    }

    @Override
    protected void doUpdateGeometryTextures() {
        Vector2f texCoord = new Vector2f();
        for (int i = 0; i < VERTICES; i++) {
            int j = i * 2;
            vertices.index(i).texCoord.getField().set(texCoord.set(GEOMETRY_TEXTURE_DATA[j], GEOMETRY_TEXTURE_DATA[j + 1]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
    }

    @Override
    protected void doUpdateGeometryVertices() {
        Vector3f[] v = computeVertices();
        int[] corners = {0, 1, 2, 3, 1, 4, 6, 2, 4, 5, 7, 6, 5, 0, 3, 7, 2, 6, 7, 3, 0, 5, 4, 1};
        for (int i = 0; i < VERTICES; i++) {
            vertices.index(i).position.getField().set(v[corners[i]]);
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
    }

}
