package com.jme3.material.lib;

import com.jme3.shader.*;
import com.jme3.shader.vars.*;

import static com.jme3.shader.struct.ShaderStructs.*;

/**
 * Shader library skinning vertices by a bone matrix buffer.
 */
public class Skinning extends Shader {

    private final Storage<BoneMatrixBlock> bones = Global.storage(1, new BoneMatrixBlock());

    /**
     * Transforms a vertex by the weighted sum of its bones' matrices.
     *
     * @param pos model space position, replaced by the skinned position
     * @param norm model space normal, replaced by the skinned normal
     * @param tan model space tangent, replaced by the skinned tangent
     * @param boneIndices indices of the vertex's bones in the bone matrix buffer
     * @param boneWeights weights of the vertex's bones
     */
    public void skinningCompute(@In @Out Vec4 pos, @In @Out Vec3 norm, @In @Out Vec3 tan, UVec4 boneIndices, Vec4 boneWeights) {
        if (calling()) {
            call(this::skinningCompute, pos, norm, tan, boneIndices, boneWeights);
            return;
        }
        Mat4 mat = new Mat4();
        mat.addLocal(var(index(bones.use().matrices, boneIndices.x())).mult(boneWeights.x()));
        mat.addLocal(var(index(bones.use().matrices, boneIndices.y())).mult(boneWeights.y()));
        mat.addLocal(var(index(bones.use().matrices, boneIndices.z())).mult(boneWeights.z()));
        mat.addLocal(var(index(bones.use().matrices, boneIndices.w())).mult(boneWeights.w()));
        pos.set(mat.mult(pos));
        Mat3 rot = mat.mat3();
        norm.set(rot.mult(norm));
        tan.set(rot.mult(tan));
    }

    /**
     * Not supported yet.
     *
     * @param modelSpacePos model space position, replaced by the morphed position
     */
    public void morphCompute(@In @Out Vec4 modelSpacePos) {
        if (calling()) {
            call(this::morphCompute, modelSpacePos);
            return;
        }
        throw new UnsupportedOperationException();
    }

}
