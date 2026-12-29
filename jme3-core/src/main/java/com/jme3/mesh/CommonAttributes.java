package com.jme3.mesh;

/**
 * Names of the vertex attributes the engine recognizes.
 */
public class CommonAttributes {

    /** Vertex position. */
    public static final String position = "position";
    /** First texture coordinate set. */
    public static final String texCoord = "texCoord";
    /** Vertex normal. */
    public static final String normal = "normal";
    /** Vertex binormal. */
    public static final String binormal = "binormal";
    /** Vertex tangent. */
    public static final String tangent = "tangent";
    /** Vertex color. */
    public static final String color = "color";

    /** Indices of the bones affecting a vertex. */
    public static final String boneIndex = "boneIndex";
    /** Bone indices for hardware skinning. */
    @Deprecated public static final String HWBoneIndex = "HWBoneIndex";
    /** Weights of the bones affecting a vertex. */
    public static final String boneWeight = "boneWeight";

    /** Bind pose position, for skinning. */
    public static final String bindPosition = "bindPosition";
    /** Bind pose normal, for skinning. */
    public static final String bindNormal = "bindNormal";
    /** Bind pose tangent, for skinning. */
    public static final String bindTangent = "bindTangent";

    /**
     * Returns the name of a texture coordinate set, counted from 1.
     *
     * @param n set number, from 1
     * @return attribute name
     */
    public static String texCoord(int n) {
        return n == 1 ? texCoord : texCoord + n;
    }

    /**
     * Returns the name of a texture coordinate set, counted from 0.
     *
     * @param n set index, from 0
     * @return attribute name
     */
    public static String texCoordZeroBased(int n) {
        return n == 0 ? texCoord : texCoord + (n + 1);
    }

}
