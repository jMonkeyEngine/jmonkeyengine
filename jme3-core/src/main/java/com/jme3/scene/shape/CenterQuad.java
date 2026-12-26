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
package com.jme3.scene.shape;

import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.mesh.BasicMesh;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.MeshBuffers;
import com.jme3.vulkan.mesh.VertexAttr;

/**
 * A static, indexed, Triangles-mode mesh for an axis-aligned rectangle in the
 * X-Y plane.
 *
 * <p>The rectangle extends from (-width/2, -height/2, 0) to
 * (width/2, height/2, 0) with normals set to (0,0,1).
 *
 * <p>This differs from {@link com.jme3.scene.shape.Quad} because it puts
 * (0,0,0) at the rectangle's center instead of in a corner.
 *
 * @author Kirill Vainer
 */
public class CenterQuad extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
    }

    private final float width;
    private final float height;

    /**
     * Instantiate an unflipped quad in the X-Y plane with the specified width
     * and height.
     *
     * @param allocator allocates the quad's vertex and index buffers
     * @param width the desired X extent or width
     * @param height the desired Y extent or height
     */
    public CenterQuad(MemoryAllocator allocator, float width, float height) {
        this(allocator, width, height, false);
    }

    /**
     * Instantiate a quad in the X-Y plane with the specified width and height.
     *
     * @param allocator allocates the quad's vertex and index buffers
     * @param width the desired X extent or width
     * @param height the desired Y extent or height
     * @param flipCoords true to flip the texture coordinates (v=0 when
     *     y=height/2) or false to leave them unflipped (v=1 when y=height/2)
     */
    public CenterQuad(MemoryAllocator allocator, float width, float height, boolean flipCoords) {
        this.width = width;
        this.height = height;

        float x = width / 2;
        float y = height / 2;
        StructList<Vertex> vertices = MeshBuffers.createVertices(allocator, new Vertex(), 4);
        addVertexBuffer(vertices);
        Vector3f pos = new Vector3f();
        Vector2f tex = new Vector2f();
        vertices.index(0).position.getField().set(pos.set(-x, -y, 0));
        vertices.index(0).texCoord.getField().set(tex.set(0, flipCoords ? 1 : 0));
        vertices.index(1).position.getField().set(pos.set(x, -y, 0));
        vertices.index(1).texCoord.getField().set(tex.set(1, flipCoords ? 1 : 0));
        vertices.index(2).position.getField().set(pos.set(x, y, 0));
        vertices.index(2).texCoord.getField().set(tex.set(1, flipCoords ? 0 : 1));
        vertices.index(3).position.getField().set(pos.set(-x, y, 0));
        vertices.index(3).texCoord.getField().set(tex.set(0, flipCoords ? 0 : 1));
        for (int i = 0; i < 4; i++) {
            vertices.index(i).normal.getField().set(Vector3f.UNIT_Z);
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        // a negative width or height (but not both) mirrors the quad, so the winding is reversed
        // to keep it front facing
        if (width * height < 0f) {
            setIndexBuffer(MeshBuffers.createIndices(allocator, 0, 2, 1, 0, 3, 2));
        } else {
            setIndexBuffer(MeshBuffers.createIndices(allocator, 0, 1, 2, 0, 2, 3));
        }

        updateBound();
    }

    /**
     * Returns the height (or Y extent).
     *
     * @return the height
     */
    public float getHeight() {
        return height;
    }

    /**
     * Returns the width (or X extent).
     *
     * @return the width
     */
    public float getWidth() {
        return width;
    }

}
