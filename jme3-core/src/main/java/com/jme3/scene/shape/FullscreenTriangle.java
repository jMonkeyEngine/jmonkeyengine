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
 * The FullscreenTriangle class defines a mesh representing a single
 * triangle that spans the entire screen. It is typically used in rendering
 * techniques where a fullscreen quad or triangle is needed, such as in
 * post-processing effects or screen-space operations.
 */
public class FullscreenTriangle extends BasicMesh {

    /**
     * Encapsulates the vertex positions for a fullscreen triangle.
     * The positions are transformed by the vertex shader to cover the entire screen.
     */
    private static final float[] POSITIONS = {
        0, 0, 0,  // -1 -1 0  after vertex shader transform
        2, 0, 0,  //  3 -1 0  after vertex shader transform
        0, 2, 0   // -1  3 0  after vertex shader transform
    };

    private static final float[] TEXCOORDS = {
        0, 0,
        2, 0,
        0, 2
    };

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
    }

    /**
     * Creates a fullscreen triangle.
     *
     * @param allocator allocates the triangle's vertex and index buffers
     */
    public FullscreenTriangle(MemoryAllocator allocator) {
        StructList<Vertex> vertices = MeshBuffers.createVertices(allocator, new Vertex(), 3);
        addVertexBuffer(vertices);
        Vector3f pos = new Vector3f();
        Vector2f tex = new Vector2f();
        for (int i = 0; i < 3; i++) {
            Vertex v = vertices.index(i);
            v.position.getField().set(pos.set(POSITIONS[i * 3], POSITIONS[i * 3 + 1], POSITIONS[i * 3 + 2]));
            v.texCoord.getField().set(tex.set(TEXCOORDS[i * 2], TEXCOORDS[i * 2 + 1]));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        setIndexBuffer(MeshBuffers.createIndices(allocator, 0, 1, 2));
        updateBound();
    }

}
