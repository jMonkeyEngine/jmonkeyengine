package com.jme3.vulkan.shadergen.lib;

import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

public class Skinning extends Shader {

    private final Storage<BoneMatrixBlock> bones = Global.storage(1, 2, new BoneMatrixBlock());

    public void skinningCompute(@In @Out Vec4 modelSpacePos) {
        call("_skinningCompute", modelSpacePos);
    }
    private void _skinningCompute(@In @Out Vec4 pos, @In @Out Vec3 norm, @In @Out Vec3 tan, UVec4 boneIndices, Vec4 boneWeights) {
        Mat4 mat = new Mat4().declare();
        mat.addLocal(bones.use().matrices.index(boneIndices.x()).mult(boneWeights.x()));
        mat.addLocal(bones.use().matrices.index(boneIndices.y()).mult(boneWeights.y()));
        mat.addLocal(bones.use().matrices.index(boneIndices.z()).mult(boneWeights.z()));
        mat.addLocal(bones.use().matrices.index(boneIndices.w()).mult(boneWeights.w()));
        pos.set(mat.mult(pos));
        Mat3 rot = mat.mat3().declare();
        norm.set(rot.mult(norm));
        tan.set(rot.mult(tan));
    }

    public void morphCompute(@In @Out Vec4 modelSpacePos) {
        call("_morphCompute", modelSpacePos);
    }
    private void _morphCompute(@In @Out Vec4 modelSpacePos) {
        throw new UnsupportedOperationException();
    }

}
