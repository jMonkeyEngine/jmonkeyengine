package com.jme3.vulkan.shadergen.lib;

import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

import static com.jme3.vulkan.shadergen.struct.ShaderStructs.*;

public class Skinning extends Shader {

    private final Storage<BoneMatrixBlock> bones = Global.storage(1, new BoneMatrixBlock());

    public void skinningCompute(@In @Out Vec4 modelSpacePos) {
        call("_skinningCompute", modelSpacePos);
    }
    private void _skinningCompute(@In @Out Vec4 pos, @In @Out Vec3 norm, @In @Out Vec3 tan, UVec4 boneIndices, Vec4 boneWeights) {
        Mat4 mat = new Mat4().declare();
        mat.addLocal(var(index(bones.use().matrices, boneIndices.x())).mult(boneWeights.x()));
        mat.addLocal(var(index(bones.use().matrices, boneIndices.y())).mult(boneWeights.y()));
        mat.addLocal(var(index(bones.use().matrices, boneIndices.z())).mult(boneWeights.z()));
        mat.addLocal(var(index(bones.use().matrices, boneIndices.w())).mult(boneWeights.w()));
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
