package com.jme3.vulkan.mesh;

public class CommonAttributes {

    public static final String position = "position";
    public static final String texCoord = "texCoord";
    public static final String normal = "normal";
    public static final String binormal = "binormal";
    public static final String tangent = "tangent";
    public static final String color = "color";

    public static final String boneIndex = "boneIndex";
    @Deprecated public static final String HWBoneIndex = "HWBoneIndex";
    public static final String boneWeight = "boneWeight";

    public static final String bindPosition = "bindPosition";
    public static final String bindNormal = "bindNormal";
    public static final String bindTangent = "bindTangent";

    public static String texCoord(int n) {
        return n == 1 ? texCoord : texCoord + n;
    }

    public static String texCoordZeroBased(int n) {
        return n == 0 ? texCoord : texCoord + (n + 1);
    }

}
