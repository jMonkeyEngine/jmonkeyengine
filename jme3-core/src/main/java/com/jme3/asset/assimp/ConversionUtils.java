/*
 Copyright (c) 2023-2026 Stephen Gold

 Redistribution and use in source and binary forms, with or without
 modification, are permitted provided that the following conditions are met:

 1. Redistributions of source code must retain the above copyright notice, this
    list of conditions and the following disclaimer.

 2. Redistributions in binary form must reproduce the above copyright notice,
    this list of conditions and the following disclaimer in the documentation
    and/or other materials provided with the distribution.

 3. Neither the name of the copyright holder nor the names of its
    contributors may be used to endorse or promote products derived from
    this software without specific prior written permission.

 THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.asset.assimp;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import org.lwjgl.assimp.AIColor4D;
import org.lwjgl.assimp.AIMatrix4x4;
import org.lwjgl.assimp.AIMetaData;
import org.lwjgl.assimp.AIMetaDataEntry;
import org.lwjgl.assimp.AIQuaternion;
import org.lwjgl.assimp.AIString;
import org.lwjgl.assimp.AIVector3D;
import org.lwjgl.assimp.Assimp;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Utility methods to convert various lwjgl-assimp data structures into
 * JMonkeyEngine objects.
 *
 * @author Stephen Gold sgold@sonic.net
 */
public class ConversionUtils {

    final private static Logger logger = Logger.getLogger(ConversionUtils.class.getName());

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private ConversionUtils() {}

    /**
     * Convert the specified {@code AIMatrix4x4} to a JMonkeyEngine matrix.
     *
     * @param matrix the matrix to convert (not null, unaffected)
     * @return a new instance (not null)
     */
    public static Matrix4f convertMatrix(AIMatrix4x4 matrix) {
        float a1 = matrix.a1();
        float a2 = matrix.a2();
        float a3 = matrix.a3();
        float a4 = matrix.a4();

        float b1 = matrix.b1();
        float b2 = matrix.b2();
        float b3 = matrix.b3();
        float b4 = matrix.b4();

        float c1 = matrix.c1();
        float c2 = matrix.c2();
        float c3 = matrix.c3();
        float c4 = matrix.c4();

        float d1 = matrix.d1();
        float d2 = matrix.d2();
        float d3 = matrix.d3();
        float d4 = matrix.d4();

        // According to documentation, an AIMatrix4x4 is row-major.
        Matrix4f result = new Matrix4f(
                a1, a2, a3, a4,
                b1, b2, b3, b4,
                c1, c2, c3, c4,
                d1, d2, d3, d4);

        return result;
    }

    /**
     * Convert the specified JMonkeyEngine matrix to an {@code AIMatrix4x4}.
     *
     * @param matrix the matrix to convert (not {@code null}, unaffected)
     * @return a new instance (not {@code null})
     */
    public static AIMatrix4x4 convertMatrix(Matrix4f matrix) {
        AIMatrix4x4 result = AIMatrix4x4.create();  // uses BufferUtils

        result.a1(matrix.m00)
                .a2(matrix.m01)
                .a3(matrix.m02)
                .a4(matrix.m03);

        result.b1(matrix.m10)
                .b2(matrix.m11)
                .b3(matrix.m12)
                .b4(matrix.m13);

        result.c1(matrix.m20)
                .c2(matrix.m21)
                .c3(matrix.m22)
                .c4(matrix.m23);

        result.d1(matrix.m30)
                .d2(matrix.m31)
                .d3(matrix.m32)
                .d4(matrix.m33);

        return result;
    }

    /**
     * Convert the specified {@code AIMetaData} to a Java map. Note: recursive!
     *
     * @param metaData (not null, unaffected)
     * @return a new Map containing all-new entries
     */
    static Map<String, Object> convertMetadata(AIMetaData metaData)
            throws IOException {
        Map<String, Object> result = new TreeMap<>();

        AIString.Buffer keys = metaData.mKeys();
        AIMetaDataEntry.Buffer pEntries = metaData.mValues();
        int numProperties = metaData.mNumProperties();
        for (int propertyI = 0; propertyI < numProperties; ++propertyI) {
            AIMetaDataEntry aiMetaDataEntry = pEntries.get(propertyI);
            Object value = convertEntry(aiMetaDataEntry);

            String key = keys.get(propertyI).dataString();
            result.put(key, value);
        }

        return result;
    }

    /**
     * Convert the specified {@code AIQuaternion} to a JMonkeyEngine quaternion.
     *
     * @param aiQuat the quaternion to convert (not null, unaffected)
     * @return a new instance (not null)
     */
    static Quaternion convertQuaternion(AIQuaternion aiQuat) {
        float w = aiQuat.w();
        float x = aiQuat.x();
        float y = aiQuat.y();
        float z = aiQuat.z();
        Quaternion result = new Quaternion(x, y, z, w);

        return result;
    }

    /**
     * Convert the specified {@code AIMatrix4x4} to a JMonkeyEngine 3-D
     * transform. Any shear in the matrix is lost.
     *
     * @param matrix the matrix to convert (not null, unaffected)
     * @return a new instance (not null)
     */
    static Transform convertTransform(AIMatrix4x4 matrix) {
        Matrix4f jmeMatrix = convertMatrix(matrix);

        float determinant = jmeMatrix.determinant();
        if (determinant <= 0f) {
            System.out.flush();
            logger.log(Level.INFO, "determinant = {0}", determinant);
            System.err.flush();
        }

        if (determinant < 0f) { // Work around JME issue #2089:
            jmeMatrix.m00 *= -1f;
            jmeMatrix.m10 *= -1f;
            jmeMatrix.m20 *= -1f;
        }

        Transform result = new Transform();
        result.fromTransformMatrix(jmeMatrix);

        if (determinant < 0f) { // Work around JME issue #2089:
            result.getScale().x *= -1f;
        }

        return result;
    }

    /**
     * Convert the specified {@code AIVector3D} to a JMonkeyEngine vector.
     *
     * @param aiVector the vector to convert (not null, unaffected)
     * @return a new instance (not null)
     */
    static Vector3f convertVector(AIVector3D aiVector) {
        float x = aiVector.x();
        float y = aiVector.y();
        float z = aiVector.z();
        Vector3f result = new Vector3f(x, y, z);

        return result;
    }

    /**
     * Convert the specified {@code AIMetaDataEntry} to a Java object. Note:
     * recursive!
     *
     * @param metaDataEntry the Assimp metadata to convert (not null,
     * unaffected)
     * @return a new object (not null)
     */
    private static Object convertEntry(AIMetaDataEntry metaDataEntry)
            throws IOException {
        ByteBuffer pVoid = metaDataEntry.mData(1);
        long address = MemoryUtil.memAddress(pVoid);

        Object result;
        int entryType = metaDataEntry.mType();
        switch (entryType) {
            case Assimp.AI_AIMETADATA:
                AIMetaData aiMetaData = AIMetaData.createSafe(address);
                result = convertMetadata(aiMetaData);
                break;

            case Assimp.AI_AISTRING:
                AIString aiString = AIString.createSafe(address);
                result = aiString.dataString();
                break;

            case Assimp.AI_AIVECTOR3D:
                AIVector3D aiVector3d = AIVector3D.createSafe(address);
                float x = aiVector3d.x();
                float y = aiVector3d.y();
                float z = aiVector3d.z();
                result = new Vector3f(x, y, z);
                break;

            case Assimp.AI_BOOL:
                ByteBuffer byteBuffer
                        = MemoryUtil.memByteBufferSafe(address, 1);
                result = (byteBuffer.get(0) != 0);
                break;

            case Assimp.AI_DOUBLE:
                DoubleBuffer doubleBuffer
                        = MemoryUtil.memDoubleBufferSafe(address, 1);
                result = doubleBuffer.get(0);
                break;

            case Assimp.AI_FLOAT:
                FloatBuffer floatBuffer
                        = MemoryUtil.memFloatBufferSafe(address, 1);
                result = floatBuffer.get(0);
                break;

            case Assimp.AI_INT32:
            case Assimp.AI_UINT32:
                IntBuffer intBuffer = MemoryUtil.memIntBufferSafe(address, 1);
                result = intBuffer.get(0);
                break;

            case Assimp.AI_INT64:
            case Assimp.AI_UINT64:
                LongBuffer longBuffer
                        = MemoryUtil.memLongBufferSafe(address, 1);
                result = longBuffer.get(0);
                break;

            default:
                String typeString = typeString(metaDataEntry);
                throw new IOException(
                        "Unexpected metadata entry type:  " + typeString);
        }

        return result;
    }

    /**
     * Convert the type of the specified {@code AIMetaDataEntry} to a string of
     * text.
     *
     * @param metaDataEntry the metadata entry to analyze (not null, unaffected)
     * @return descriptive text (not null)
     */
    private static String typeString(AIMetaDataEntry metaDataEntry) {
        String result;
        int info = metaDataEntry.mType();
        switch (info) {
            case Assimp.AI_AIMETADATA:
                result = "AIMETADATA";
                break;
            case Assimp.AI_AISTRING:
                result = "AISTRING";
                break;
            case Assimp.AI_AIVECTOR3D:
                result = "AIVECTOR3D";
                break;
            case Assimp.AI_BOOL:
                result = "BOOL";
                break;
            case Assimp.AI_DOUBLE:
                result = "DOUBLE";
                break;
            case Assimp.AI_FLOAT:
                result = "FLOAT";
                break;
            case Assimp.AI_INT32:
                result = "INT32";
                break;
            case Assimp.AI_INT64:
                result = "INT64";
                break;
            case Assimp.AI_META_MAX:
                result = "META_MAX";
                break;
            case Assimp.AI_UINT32:
                result = "UINT32";
                break;
            case Assimp.AI_UINT64:
                result = "UINT64";
                break;
            default:
                result = "MDE_" + info;
                break;
        }
        return result;
    }

    /**
     * Convert the specified {@code AIColor4D} to a JMonkeyEngine color.
     *
     * @param aiColor the color to convert (not null, unaffected)
     * @return a new instance (not null)
     */
    static ColorRGBA convertColor(AIColor4D aiColor) {
        return new ColorRGBA(aiColor.r(), aiColor.g(), aiColor.b(), aiColor.a());
    }

}
