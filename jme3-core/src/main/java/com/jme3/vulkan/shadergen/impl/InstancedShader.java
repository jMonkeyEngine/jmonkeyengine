package com.jme3.vulkan.shadergen.impl;

import com.jme3.math.Matrix4f;
import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.material.experimental.InstancedTechnique;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

/**
 * Base of shaders drawn instanced by an {@link InstancedTechnique}. Everything that differs
 * between the instances of a draw is read from storage buffers in set {@value #INSTANCE_SET} by
 * instance index, which is {@link DrawConstants#firstInstance} plus the index within the draw:
 * <ul>
 *     <li>the instance's {@link #getWorldMatrices() world matrix},</li>
 *     <li>the {@link #getInstanceIndices() indices} of its material and first bone matrix,</li>
 *     <li>its material, {@link #getMaterialVectors()} vec4 per material in the
 *     {@link #getMaterials() material buffer}, laid out as the technique's material struct is in
 *     std430,</li>
 *     <li>and, if the {@link #getSkinning() skinning} constant is true, its bone matrices in the
 *     {@link #getBoneMatrices() bone matrix buffer}.</li>
 * </ul>
 * Subclasses write their entry points with the protected helpers, e.g. {@link #instance()},
 * {@link #modelMatrix} and {@link #materialVector}.
 */
public abstract class InstancedShader extends Shader {

    /**
     * Descriptor set of the instance, material and bone matrix buffers.
     */
    public static final int INSTANCE_SET = 0;

    /**
     * Values shared by every instance of a draw.
     */
    public static class DrawConstants extends StructVar {
        public final Field<Matrix4f, Mat4> viewProjection = add(new Field<>(new Matrix4f(), Mat4::new));
        /**
         * Index of the draw's first instance in the instance buffers. Pushed rather than given as
         * the draw's first instance, since OpenGL does not add that to the instance index.
         */
        public final Field<Integer, Int> firstInstance = add(new Field<>(0, Int::new));
        /**
         * Index of the {@link com.jme3.shadow.ShadowPass shadow pass} being rendered. Only read by
         * shadow entry points.
         */
        public final Field<Integer, Int> shadowPass = add(new Field<>(0, Int::new));
        { setupLayout(StructLayout.std140); }
    }

    public static class WorldMatrixBlock extends StructVar {
        public final RuntimeArray<Mat4> matrices = add(new RuntimeArray<>(Mat4.class));
        { setupLayout(StructLayout.std430); }
    }

    /**
     * Per instance: x is the index of the instance's material, y the index of its first bone
     * matrix (only read if the mesh is skinned).
     */
    public static class InstanceIndexBlock extends StructVar {
        public final RuntimeArray<IVec2> indices = add(new RuntimeArray<>(IVec2.class));
        { setupLayout(StructLayout.std430); }
    }

    /**
     * Every material, {@link #getMaterialVectors()} vec4 each.
     */
    public static class MaterialBlock extends StructVar {
        public final RuntimeArray<Vec4> data = add(new RuntimeArray<>(Vec4.class));
        { setupLayout(StructLayout.std430); }
    }

    private final PushConstants<DrawConstants> constants = Global.pushConstants(new DrawConstants());
    private final Storage<WorldMatrixBlock> worldMatrices = Global.storage(INSTANCE_SET, new WorldMatrixBlock());
    private final Storage<InstanceIndexBlock> instanceIndices = Global.storage(INSTANCE_SET, new InstanceIndexBlock());
    private final Storage<MaterialBlock> materials = Global.storage(INSTANCE_SET, new MaterialBlock());
    private final Storage<BoneMatrixBlock> boneMatrices = Global.storage(INSTANCE_SET, new BoneMatrixBlock());
    private final Specialization<Bool> skinning = Global.specialization(False());
    private final int materialVectors;

    /**
     * @param name tag of the entry points to compile
     * @param materialVectors number of vec4 a material occupies in the material buffer
     */
    protected InstancedShader(String name, int materialVectors) {
        super(name);
        if (materialVectors < 1) {
            throw new IllegalArgumentException("A material must occupy at least one vector: " + materialVectors);
        }
        this.materialVectors = materialVectors;
    }

    /**
     * Declares the index of the instance being drawn in the instance buffers.
     *
     * @return declared variable of the instance index
     */
    protected Int instance() {
        return constants.use().firstInstance.use().add(gl.instanceIndex).declare();
    }

    /**
     * Declares the matrix transforming the instance's vertices from model to world space: its
     * world matrix, multiplied by its skinning matrix if {@link #getSkinning() skinning} is true.
     * Stages that must produce the same depth should all transform positions with this matrix.
     *
     * @param instance index of the instance
     * @param boneIndex indices of the vertex's bones, relative to the instance's first bone
     * @param boneWeight weights of the vertex's bones
     * @return declared variable of the matrix
     */
    protected Mat4 modelMatrix(Int instance, IVec4 boneIndex, Vec4 boneWeight) {
        Mat4 model = new Mat4(worldMatrices.use().matrices.index(instance)).declare();
        If(skinning.use(), () -> {
            StructVar.RuntimeArray<Mat4> m = boneMatrices.use().matrices;
            Int first = instanceIndices.use().indices.index(instance).y().declare();
            Mat4 skin = m.index(first.add(boneIndex.x())).mult(boneWeight.x())
                    .add(m.index(first.add(boneIndex.y())).mult(boneWeight.y()))
                    .add(m.index(first.add(boneIndex.z())).mult(boneWeight.z()))
                    .add(m.index(first.add(boneIndex.w())).mult(boneWeight.w())).declare();
            model.set(model.mult(skin));
        });
        return model;
    }

    /**
     * @param instance index of the instance
     * @return index of the instance's material
     */
    protected Int materialIndex(Int instance) {
        return instanceIndices.use().indices.index(instance).x();
    }

    /**
     * Reads one vector of a material.
     *
     * @param material index of the material
     * @param vector index of the vector within the material, less than {@link #getMaterialVectors()}
     * @return the vector
     */
    protected Vec4 materialVector(Int material, int vector) {
        if (vector < 0 || vector >= materialVectors) {
            throw new IndexOutOfBoundsException("Material vector " + vector + " out of bounds for " + materialVectors + " vectors.");
        }
        return materials.use().data.index(material.mult(materialVectors).add(vector));
    }

    /**
     * @return the view projection matrix shared by the draw's instances
     */
    protected Mat4 viewProjection() {
        return constants.use().viewProjection.use();
    }

    /**
     * @return index of the shadow pass being rendered
     */
    protected Int shadowPass() {
        return constants.use().shadowPass.use();
    }

    public PushConstants<DrawConstants> getConstants() {
        return constants;
    }

    public Storage<WorldMatrixBlock> getWorldMatrices() {
        return worldMatrices;
    }

    public Storage<InstanceIndexBlock> getInstanceIndices() {
        return instanceIndices;
    }

    public Storage<MaterialBlock> getMaterials() {
        return materials;
    }

    public Storage<BoneMatrixBlock> getBoneMatrices() {
        return boneMatrices;
    }

    /**
     * @return specialization constant that is true if vertices are skinned
     */
    public Specialization<Bool> getSkinning() {
        return skinning;
    }

    /**
     * @return number of vec4 a material occupies in the material buffer
     */
    public int getMaterialVectors() {
        return materialVectors;
    }

}
