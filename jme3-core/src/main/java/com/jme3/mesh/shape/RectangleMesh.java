/*
 * Copyright (c) 2021 jMonkeyEngine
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

import com.jme3.math.Rectangle;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.memory.MemoryAllocator;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.Commands;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.MeshBuffers;
import com.jme3.mesh.VertexAttr;

import java.nio.ByteBuffer;

/**
 * A static, indexed, Triangle-mode mesh that renders a rectangle or
 * parallelogram, with customizable normals and texture coordinates.
 *
 * <p>It uses a {@link com.jme3.math.Rectangle} to locate its vertices, which
 * are named as follows:
 *
 * <pre>
 *     C +----+ D
 *       |\   |
 *       | \  |
 *       |  \ |
 *       |   \|
 *     A +----+ B
 * </pre>
 *
 * <p>In the vertex buffers, the order of the vertices is A, B, D, then C.
 *
 * <p>The default texture coordinates have:<ul>
 * <li>U=0 at vertices A and C</li>
 * <li>U=1 at vertices B and D</li>
 * <li>V=0 at vertices A and B</li>
 * <li>V=1 at vertices C and D</li></ul>
 *
 * @author Francivan Bezerra
 */
public class RectangleMesh extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec3Field> normal = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    private final StructList<Vertex> vertices;

    /**
     * Used to locate the vertices and calculate a default normal.
     */
    private Rectangle rectangle;

    /**
     * Texture coordinates in A-B-D-C order.
     */
    private Vector2f[] texCoords;

    /**
     * Normal direction for all 4 vertices.
     */
    private Vector3f normal;

    /**
     * Used to indicate whether this mesh is flipped.
     */
    private boolean flipped;

    /**
     * Instantiates a unit-square mesh in the X-Y plane, centered at (0.5, 0.5),
     * with normals in the +Z direction.
     *
     * @param allocator allocates the mesh's vertex and index buffers
     */
    public RectangleMesh(MemoryAllocator allocator) {
        this(allocator, new Rectangle(new Vector3f(), new Vector3f(1, 0, 0), new Vector3f(0, 1, 0)));
    }

    /**
     * Instantiates a rectangle or parallelogram mesh based on the specified
     * {@link com.jme3.math.Rectangle}.
     *
     * @param allocator allocates the mesh's vertex and index buffers
     * @param rectangle to locate the vertices and set the normals (not null,
     *     alias created)
     */
    public RectangleMesh(MemoryAllocator allocator, Rectangle rectangle) {
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), 4);
        addVertexBuffer(vertices);
        // rewritten by each update, since flipping reverses the triangles
        setIndexBuffer(MeshBuffers.createIndices(allocator, 0, 0, 0, 0, 0, 0));
        this.rectangle = rectangle;
        this.texCoords = new Vector2f[] {
                new Vector2f(0, 0),
                new Vector2f(1, 0),
                new Vector2f(1, 1),
                new Vector2f(0, 1)
        };
        flipped = false;
        updateMesh();
    }

    /**
     * Instantiates a rectangle or parallelogram mesh based on 3 specified
     * vertex positions.
     *
     * @param allocator allocates the mesh's vertex and index buffers
     * @param a the mesh position of vertex A (not null, alias created)
     * @param b the mesh position of vertex B (not null, alias created)
     * @param c the mesh position of vertex C (not null, alias created)
     */
    public RectangleMesh(MemoryAllocator allocator, Vector3f a, Vector3f b, Vector3f c) {
        this(allocator, new Rectangle(a, b, c));
    }

    /**
     * Provides access to the internal {@link com.jme3.math.Rectangle} on which
     * the mesh is based.
     *
     * @return the pre-existing instance (do not modify!)
     */
    public Rectangle getRectangle() {
        return rectangle;
    }

    /**
     * Sets the {@link com.jme3.math.Rectangle} and updates the mesh
     * accordingly.
     *
     * @param rectangle the desired Rectangle (not null, alias created)
     */
    public void setRectangle(Rectangle rectangle) {
        this.rectangle = rectangle;
        updateMesh();
    }

    /**
     * Provides access to the internal texture-coordinate array.
     *
     * @return the pre-existing array of length 4 (do not modify!)
     */
    public Vector2f[] getTexCoords() {
        return texCoords;
    }

    /**
     * Sets the texture coordinates and updates the mesh accordingly.
     *
     * @param texCoords the desired texture coordinates for each vertex (not
     *     null, alias created)
     * @throws IllegalArgumentException if the array length isn't exactly 4
     */
    public void setTexCoords(Vector2f[] texCoords) throws IllegalArgumentException {
        if (texCoords.length != 4) {
            throw new IllegalArgumentException(
                    "Texture coordinates are 4 vertices, therefore a Vector2f array of length 4 must be provided.");
        }
        this.texCoords = texCoords;
        updateMesh();
    }

    /**
     * Provides access to the internal normal-direction vector.
     *
     * @return the pre-existing vector (do not modify!)
     */
    public Vector3f getNormal() {
        return normal;
    }

    /**
     * Flips this mesh by reversing its normal vector direction and
     * setting the {@code flipped} variable accordingly. This variable
     * will be used by the {@code updateMesh()} method to rearrange
     * the index buffer.
     */
    public void flip() {
        normal.negateLocal();
        flipped = !flipped;
        updateMesh();
    }

    /**
     * Rewrites the vertex and index data from the rectangle, normal and flip state.
     */
    protected void updateMesh() {
        Vector3f d = rectangle.calculateD();
        Vector3f[] positions = {rectangle.getA(), rectangle.getB(), d, rectangle.getC()};
        if (normal == null) {
            normal = rectangle.calculateNormal(null);
        }
        for (int i = 0; i < 4; i++) {
            Vertex v = vertices.index(i);
            v.position.getField().set(positions[i]);
            v.normal.getField().set(normal);
            v.texCoord.getField().set(texCoords[i]);
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        short[] indices = flipped ? new short[]{1, 0, 3, 3, 2, 1} : new short[]{3, 0, 1, 1, 2, 3};
        GpuBuffer indexBuf = getIndexBuffer().getBuffer();
        ByteBuffer bytes = indexBuf.cache().getBytes();
        for (int i = 0; i < indices.length; i++) {
            bytes.putShort(i * Short.BYTES, indices[i]);
        }
        try (Commands.Session session = Commands.acquire()) {
            indexBuf.flushCache(session.get());
        }

        updateBound();
    }
}
