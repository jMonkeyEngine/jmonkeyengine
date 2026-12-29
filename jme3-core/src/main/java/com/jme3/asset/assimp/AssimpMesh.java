package com.jme3.asset.assimp;

import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.StructList;
import com.jme3.memory.MemoryAllocator;
import com.jme3.mesh.BasicIndexBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.buffer.LocalBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.Commands;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.IndexType;
import com.jme3.mesh.VertexAttr;
import com.jme3.pipeline.Topology;
import org.lwjgl.PointerBuffer;
import org.lwjgl.assimp.AIColor4D;
import org.lwjgl.assimp.AIFace;
import org.lwjgl.assimp.AIMesh;
import org.lwjgl.assimp.AIVector3D;
import org.lwjgl.assimp.Assimp;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Mesh converted from an Assimp {@link AIMesh}. Each vertex attribute is held in its own
 * vertex buffer in device local memory.
 *
 * <p>Positions, normals and colors are copied directly from Assimp's arrays, which have the
 * same layout. Tangents gain their handedness in w, computed from the bitangents, and texture
 * coordinates are narrowed from Assimp's three components to two.</p>
 */
public class AssimpMesh extends BasicMesh {

    /**
     * Vertex position struct.
     */
    public static class Position extends OptimalStruct {
        /** Position. */
        public final VertexAttr<Vec3Field> pos = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    /**
     * Vertex normal struct.
     */
    public static class Normal extends OptimalStruct {
        /** Normal. */
        public final VertexAttr<Vec3Field> norm = add(new VertexAttr<>(CommonAttributes.normal, new Vec3Field()));
    }

    /**
     * Vertex color struct.
     */
    public static class Color extends OptimalStruct {
        /** Color. */
        public final VertexAttr<ColorField> color = add(new VertexAttr<>(CommonAttributes.color, new ColorField()));
    }

    /**
     * Vertex tangent struct.
     */
    public static class Tangent extends OptimalStruct {
        /** Tangent. */
        public final VertexAttr<Vec4Field> tan = add(new VertexAttr<>(CommonAttributes.tangent, new Vec4Field()));
    }

    /**
     * Texture coordinate struct.
     */
    public static class TexCoord extends OptimalStruct {
        /** Texture coordinate. */
        public final VertexAttr<Vec2Field> tex;
        /**
         * Creates a struct for a texture coordinate set.
         *
         * @param n set index, from 0
         */
        public TexCoord(int n) {
            tex = add(new VertexAttr<>(CommonAttributes.texCoordZeroBased(n), new Vec2Field()));
        }
    }

    private final MemoryAllocator allocator;
    private final List<GpuBuffer> uploads = new ArrayList<>();

    /**
     * Converts {@code aiMesh}, uploading its data to the device. Outside a
     * {@link Commands command session} the upload has completed on return.
     *
     * @param allocator allocates the mesh's buffers
     * @param aiMesh mesh to convert, which must consist of one primitive type (as
     *               {@link AssimpProcessFlag#SORT_BY_PTYPE} ensures) other than polygons (as
     *               {@link AssimpProcessFlag#TRIANGULATE} ensures)
     * @throws IllegalArgumentException if {@code aiMesh} mixes primitive types or has polygons
     */
    public AssimpMesh(MemoryAllocator allocator, AIMesh aiMesh) {
        this.allocator = allocator;
        int vertices = aiMesh.mNumVertices();
        int primitive = selectPrimitive(aiMesh);

        copyVec3(aiMesh.mVertices(), new Position(), vertices);
        copyVec3(aiMesh.mNormals(), new Normal(), vertices);
        loadTangents(aiMesh, vertices);
        loadColors(aiMesh.mColors(0), vertices);
        loadTexCoords(aiMesh, vertices);
        loadIndices(aiMesh, primitive, vertices);

        try (Commands.Session s = Commands.acquire()) {
            CommandBuffer cmd = s.get();
            for (GpuBuffer b : uploads) {
                b.flushCache(cmd);
            }
        }
        uploads.clear();

        updateBound();
    }

    private int selectPrimitive(AIMesh aiMesh) {
        int types = aiMesh.mPrimitiveTypes() & ~Assimp.aiPrimitiveType_NGONEncodingFlag;
        switch (types) {
            case Assimp.aiPrimitiveType_POINT:
                setTopology(Topology.PointList);
                return 1;
            case Assimp.aiPrimitiveType_LINE:
                setTopology(Topology.LineList);
                return 2;
            case Assimp.aiPrimitiveType_TRIANGLE:
                setTopology(Topology.TriangleList);
                return 3;
            default:
                throw new IllegalArgumentException("Mesh \"" + aiMesh.mName().dataString()
                        + "\" has primitive types " + Integer.toBinaryString(types)
                        + "; load it with the SORT_BY_PTYPE and TRIANGULATE flags.");
        }
    }

    private <T extends OptimalStruct> StructList<T> createVertexBuffer(T struct, int vertices) {
        StructList<T> vb = StructArray.listOptimal(struct, vertices,
                n -> new LocalBuffer(allocator, n, GpuBuffer.Role.Vertex));
        vb.ensureLength(vertices);
        uploads.add(vb.getBuffer());
        addVertexBuffer(vb);
        return vb;
    }

    /**
     * @return address of the first byte of {@code vb}'s cache, which is marked as written in its entirety
     */
    private static long writeAll(StructList<?> vb) {
        int size = vb.length() * vb.stride();
        vb.getBuffer().cache().stage(0, size);
        return vb.getBuffer().cache().getBaseAddress();
    }

    private void copyVec3(AIVector3D.Buffer src, OptimalStruct struct, int vertices) {
        if (src == null) {
            return;
        }
        StructList<?> vb = createVertexBuffer(struct, vertices);
        assert vb.stride() == AIVector3D.SIZEOF : "Vertex layout differs from Assimp's.";
        MemoryUtil.memCopy(src.address(), writeAll(vb), (long)vertices * AIVector3D.SIZEOF);
    }

    private void loadColors(AIColor4D.Buffer src, int vertices) {
        if (src == null) {
            return;
        }
        StructList<?> vb = createVertexBuffer(new Color(), vertices);
        assert vb.stride() == AIColor4D.SIZEOF : "Vertex layout differs from Assimp's.";
        MemoryUtil.memCopy(src.address(), writeAll(vb), (long)vertices * AIColor4D.SIZEOF);
    }

    private void loadTangents(AIMesh aiMesh, int vertices) {
        AIVector3D.Buffer tangents = aiMesh.mTangents();
        if (tangents == null) {
            return;
        }
        AIVector3D.Buffer normals = aiMesh.mNormals();
        AIVector3D.Buffer bitangents = aiMesh.mBitangents();
        StructList<?> vb = createVertexBuffer(new Tangent(), vertices);
        long dst = writeAll(vb);
        int stride = vb.stride();
        long t = tangents.address();
        long n = normals != null ? normals.address() : 0L;
        long b = bitangents != null ? bitangents.address() : 0L;
        for (int i = 0; i < vertices; i++, dst += stride) {
            long o = (long)i * AIVector3D.SIZEOF;
            float tx = MemoryUtil.memGetFloat(t + o);
            float ty = MemoryUtil.memGetFloat(t + o + 4);
            float tz = MemoryUtil.memGetFloat(t + o + 8);
            float w = 1f;
            if (n != 0L && b != 0L) {
                float nx = MemoryUtil.memGetFloat(n + o);
                float ny = MemoryUtil.memGetFloat(n + o + 4);
                float nz = MemoryUtil.memGetFloat(n + o + 8);
                // the bitangent is cross(normal, tangent) * w
                float cx = ny * tz - nz * ty;
                float cy = nz * tx - nx * tz;
                float cz = nx * ty - ny * tx;
                float dot = cx * MemoryUtil.memGetFloat(b + o) + cy * MemoryUtil.memGetFloat(b + o + 4)
                        + cz * MemoryUtil.memGetFloat(b + o + 8);
                w = dot < 0f ? -1f : 1f;
            }
            MemoryUtil.memPutFloat(dst, tx);
            MemoryUtil.memPutFloat(dst + 4, ty);
            MemoryUtil.memPutFloat(dst + 8, tz);
            MemoryUtil.memPutFloat(dst + 12, w);
        }
    }

    private void loadTexCoords(AIMesh aiMesh, int vertices) {
        IntBuffer numComponents = aiMesh.mNumUVComponents();
        PointerBuffer channels = aiMesh.mTextureCoords();
        int count = Math.min(numComponents.capacity(), channels.capacity());
        for (int i = 0; i < count; i++) {
            AIVector3D.Buffer src = aiMesh.mTextureCoords(i);
            if (src == null) {
                continue;
            }
            // 1 component coordinates leave v at zero; the third component of 3D ones is dropped
            StructList<?> vb = createVertexBuffer(new TexCoord(i), vertices);
            long dst = writeAll(vb);
            int stride = vb.stride();
            long s = src.address();
            for (int j = 0; j < vertices; j++, dst += stride, s += AIVector3D.SIZEOF) {
                MemoryUtil.memPutFloat(dst, MemoryUtil.memGetFloat(s));
                MemoryUtil.memPutFloat(dst + 4, MemoryUtil.memGetFloat(s + 4));
            }
        }
    }

    private void loadIndices(AIMesh aiMesh, int primitive, int vertices) {
        int faces = aiMesh.mNumFaces();
        if (faces == 0) {
            return;
        }
        IndexType type = vertices <= 0x10000 ? IndexType.UInt16 : IndexType.UInt32;
        int indices = faces * primitive;
        GpuBuffer buffer = new LocalBuffer(allocator, indices * type.getBytes(), GpuBuffer.Role.Index);
        long dst = buffer.cache().getBaseAddress();
        buffer.cache().stage(0, indices * type.getBytes());
        AIFace.Buffer src = aiMesh.mFaces();
        for (int i = 0; i < faces; i++) {
            AIFace face = src.get(i);
            assert face.mNumIndices() == primitive : "Face has " + face.mNumIndices()
                    + " indices instead of " + primitive + ".";
            IntBuffer faceIndices = face.mIndices();
            for (int j = 0; j < primitive; j++) {
                int index = faceIndices.get(j);
                if (type == IndexType.UInt16) {
                    MemoryUtil.memPutShort(dst, (short)index);
                    dst += Short.BYTES;
                } else {
                    MemoryUtil.memPutInt(dst, index);
                    dst += Integer.BYTES;
                }
            }
        }
        uploads.add(buffer);
        setIndexBuffer(new BasicIndexBuffer(type, buffer));
    }

}
