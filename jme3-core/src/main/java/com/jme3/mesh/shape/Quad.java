/*
 * Copyright (c) 2009-2019 jMonkeyEngine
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
 * <code>Quad</code> represents a rectangular plane in space
 * defined by 4 vertices. The quad's lower-left side is contained
 * at the local space origin (0, 0, 0), while the upper-right
 * side is located at the width/height coordinates (width, height, 0).
 *
 * @author Kirill Vainer
 */
public class Quad extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
    }

    private final MemoryAllocator allocator;
    private final StructList<Vertex> vertices;
    private float width;
    private float height;

    /**
     * Create a quad with the given width and height. The quad
     * is always created in the XY plane.
     *
     * @param allocator allocates the quad's vertex and index buffers
     * @param width The X extent or width
     * @param height The Y extent or width
     */
    public Quad(MemoryAllocator allocator, float width, float height) {
        this(allocator, width, height, false);
    }

    /**
     * Create a quad with the given width and height. The quad
     * is always created in the XY plane.
     *
     * @param allocator allocates the quad's vertex and index buffers
     * @param width The X extent or width
     * @param height The Y extent or width
     * @param flipCoords If true, the texture coordinates will be flipped
     * along the Y axis.
     */
    public Quad(MemoryAllocator allocator, float width, float height, boolean flipCoords) {
        this.allocator = allocator;
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), 4);
        addVertexBuffer(vertices);
        for (int i = 0; i < 4; i++) {
            vertices.index(i).normal.getField().set(Vector3f.UNIT_Z);
        }
        updateGeometry(width, height, flipCoords);
    }

    /**
     * Returns the height.
     *
     * @return height
     */
    public float getHeight() {
        return height;
    }

    /**
     * Returns the width.
     *
     * @return width
     */
    public float getWidth() {
        return width;
    }

    /**
     * Resizes the quad.
     *
     * @param width width
     * @param height height, negative to mirror
     */
    public void updateGeometry(float width, float height) {
        updateGeometry(width, height, false);
    }

    /**
     * Resizes the quad.
     *
     * @param width width
     * @param height height, negative to mirror
     * @param flipCoords true to flip the texture coordinates vertically
     */
    public void updateGeometry(float width, float height, boolean flipCoords) {
        // a negative height mirrors the quad, so the winding is reversed to keep it front facing
        boolean wasMirrored = getIndexBuffer() != null && this.height < 0;
        this.width = width;
        this.height = height;
        Vector3f pos = new Vector3f();
        Vector2f tex = new Vector2f();
        vertices.index(0).position.getField().set(pos.set(0, 0, 0));
        vertices.index(0).texCoord.getField().set(tex.set(0, flipCoords ? 1 : 0));
        vertices.index(1).position.getField().set(pos.set(width, 0, 0));
        vertices.index(1).texCoord.getField().set(tex.set(1, flipCoords ? 1 : 0));
        vertices.index(2).position.getField().set(pos.set(width, height, 0));
        vertices.index(2).texCoord.getField().set(tex.set(1, flipCoords ? 0 : 1));
        vertices.index(3).position.getField().set(pos.set(0, height, 0));
        vertices.index(3).texCoord.getField().set(tex.set(0, flipCoords ? 0 : 1));
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        if (getIndexBuffer() == null || wasMirrored != height < 0) {
            if (height < 0) {
                MeshBuffers.replaceIndices(this, allocator, 0, 2, 1, 0, 3, 2);
            } else {
                MeshBuffers.replaceIndices(this, allocator, 0, 1, 2, 0, 2, 3);
            }
        }

        updateBound();
    }

}
