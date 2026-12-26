package com.jme3.vulkan.mesh;

import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.BasicIndexBuffer;
import com.jme3.vulkan.buffer.IdxBuffer;
import com.jme3.vulkan.buffer.LodIndexBuffer;
import com.jme3.vulkan.commands.Commands;

import java.nio.ByteBuffer;

/**
 * Creates the host-writable vertex and index buffers of procedurally generated meshes.
 */
public final class MeshBuffers {

    private MeshBuffers() {}

    /**
     * Creates a vertex list of {@code length} vertices, laid out optimally in host-writable
     * vertex buffers.
     * <p>
     * To change the vertex count later, {@link StructList#clear() clear} the list before
     * {@link StructList#ensureLength(int) ensuring} the new length, so a grown buffer does not
     * need the old contents copied into it (which requires a command session).
     *
     * @param allocator allocates the vertex buffers
     * @param vertex reusable vertex struct, which determines the layout
     * @param length number of vertices
     * @return new vertex list
     * @param <T> vertex struct type
     */
    public static <T extends Struct> StructList<T> createVertices(MemoryAllocator allocator, T vertex, int length) {
        StructList<T> vertices = StructArray.listOptimal(vertex, length,
                bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Vertex));
        vertices.ensureLength(length);
        return vertices;
    }

    /**
     * Creates a host-writable index buffer holding {@code indices}, as 16-bit indices if every
     * index fits, otherwise as 32-bit indices.
     *
     * @param allocator allocates the index buffer
     * @param indices vertex indices
     * @return new index buffer
     */
    public static IdxBuffer createIndices(MemoryAllocator allocator, int... indices) {
        IndexType type = indexTypeOf(indices);
        GpuBuffer buf = allocator.createBuffer(BufferType.Dynamic, indices.length * type.getBytes(), GpuBuffer.Role.Index);
        putIndices(buf.cache().getBytes(), type, 0, indices);
        try (Commands.Session session = Commands.acquire()) {
            buf.flushCache(session.get());
        }
        return new BasicIndexBuffer(type, buf);
    }

    /**
     * Creates a host-writable index buffer holding a LOD per array of {@code levels}, one after
     * another in a single buffer, as 16-bit indices if every index fits, otherwise as 32-bit
     * indices.
     *
     * @param allocator allocates the index buffer
     * @param levels vertex indices of each LOD, from the most detailed to the least
     * @return new index buffer
     * @throws IllegalArgumentException if no LODs are given, or more than one is and one of them
     *                                  is empty
     */
    public static LodIndexBuffer createLodIndices(MemoryAllocator allocator, int[]... levels) {
        if (levels.length == 0) {
            throw new IllegalArgumentException("An index buffer needs at least one LOD.");
        }
        int[] firstIndices = new int[levels.length];
        int[] indexCounts = new int[levels.length];
        int total = 0;
        IndexType type = IndexType.UInt16;
        for (int l = 0; l < levels.length; l++) {
            // checked before allocating, so a rejected LOD does not leak the buffer
            if (levels[l].length == 0 && levels.length > 1) {
                throw new IllegalArgumentException("LOD " + l + " is empty: LODs cannot be skipped.");
            }
            firstIndices[l] = total;
            indexCounts[l] = levels[l].length;
            total += levels[l].length;
            if (indexTypeOf(levels[l]) == IndexType.UInt32) {
                type = IndexType.UInt32;
            }
        }
        GpuBuffer buf = allocator.createBuffer(BufferType.Dynamic, total * type.getBytes(), GpuBuffer.Role.Index);
        ByteBuffer bytes = buf.cache().getBytes();
        for (int l = 0; l < levels.length; l++) {
            putIndices(bytes, type, firstIndices[l], levels[l]);
        }
        try (Commands.Session session = Commands.acquire()) {
            buf.flushCache(session.get());
        }
        return new LodIndexBuffer(type, buf, firstIndices, indexCounts);
    }

    private static IndexType indexTypeOf(int[] indices) {
        int max = 0;
        for (int i : indices) {
            max = Math.max(max, i);
        }
        return max <= 0xFFFF ? IndexType.UInt16 : IndexType.UInt32;
    }

    private static void putIndices(ByteBuffer bytes, IndexType type, int first, int[] indices) {
        for (int i = 0; i < indices.length; i++) {
            if (type == IndexType.UInt16) {
                bytes.putShort((first + i) * Short.BYTES, (short)indices[i]);
            } else {
                bytes.putInt((first + i) * Integer.BYTES, indices[i]);
            }
        }
    }

    /**
     * Sets {@code mesh}'s index buffer to a new one holding {@code indices}, and destroys
     * the index buffer it replaces.
     *
     * @param mesh mesh to set the indices of
     * @param allocator allocates the index buffer
     * @param indices vertex indices
     */
    public static void replaceIndices(BasicMesh mesh, MemoryAllocator allocator, int... indices) {
        IdxBuffer old = mesh.getIndexBuffer();
        mesh.setIndexBuffer(createIndices(allocator, indices));
        if (old != null) {
            old.getBuffer().destroy();
        }
    }

}
