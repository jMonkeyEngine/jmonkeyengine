package com.jme3.vulkan.shadergen.impl;

import com.jme3.math.Matrix4f;
import com.jme3.shadow.ShadowLibrary;
import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.material.experimental.PBRTechnique;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

/**
 * Shader implementation for {@link PBRTechnique}: flat base color, metallic, and roughness, with
 * an optional normal map. Lighting is not implemented yet, so fragments are given the base color.
 * <p>
 * Meshes are drawn instanced. Everything that differs between instances is read from storage
 * buffers by instance index ({@link DrawConstants#firstInstance} plus the index within the draw):
 * the {@link #getWorldMatrices() world matrix}, and the {@link #getInstanceIndices() indices} of
 * the instance's material in the {@link #getMaterials() material buffer} and of its first bone
 * matrix in the {@link #getBoneMatrices() bone matrix buffer}. Vertices are skinned when the
 * {@link #getSkinning() skinning} specialization constant is true.
 * <p>
 * Nodes cast and receive shadows with the {@value ShadowLibrary#PRE_SHADOW} and
 * {@value ShadowLibrary#POST_SHADOW} entry points, which read instances the same way and compute
 * shadows with the {@link #getShadows() shadow library}.
 */
@ShadingLangs(glsl = 460)
public class PBR extends Shader {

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
         * the post shadow entry points.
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
     * Two vec4 per material: the base color, then metallic, roughness and two unused components.
     * This is how {@link PBRTechnique.Material} is laid out in std430.
     */
    public static class MaterialBlock extends StructVar {
        public final RuntimeArray<Vec4> data = add(new RuntimeArray<>(Vec4.class));
        { setupLayout(StructLayout.std430); }
    }

    private final PushConstants<DrawConstants> constants = Global.pushConstants(new DrawConstants());
    private final Storage<WorldMatrixBlock> worldMatrices = Global.storage(0, 0, new WorldMatrixBlock());
    private final Storage<InstanceIndexBlock> instanceIndices = Global.storage(0, 1, new InstanceIndexBlock());
    private final Storage<MaterialBlock> materials = Global.storage(0, 2, new MaterialBlock());
    private final Storage<BoneMatrixBlock> boneMatrices = Global.storage(0, 3, new BoneMatrixBlock());

    private final Sampler<Sampler2D> colorMap = Global.sampler(1, 0, new Sampler2D());
    private final Sampler<Sampler2D> normalMap = Global.sampler(1, 1, new Sampler2D());

    private final Specialization<Bool> skinning = Global.specialization(0, False());

    private final ShadowLibrary shadows = new ShadowLibrary();

    public PBR() {
        super();
    }

    /**
     * @param name tag of the entry points to compile
     */
    public PBR(String name) {
        super(name);
    }

    /**
     * Transforms vertices into clip space, skinning them first if the mesh is skinned. The
     * normal, tangent, and position passed on are in world space.
     */
    @EntryPoint(stage = ShaderStage.Vertex)
    public void vertex(@Attr(loc=0, name="position") Vec3 position,
                       @Attr(loc=1, name="texCoord") Vec2 texCoord,
                       @Attr(loc=2, name="normal") Vec3 normal,
                       @Attr(loc=3, name="tangent") Vec4 tangent,
                       @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                       @Attr(loc=5, name="boneWeight") Vec4 boneWeight,
                       @Out(0) Vec2 outTexCoord,
                       @Out(1) Vec3 outNormal,
                       @Out(2) Vec4 outTangent,
                       @Out(3) Vec3 outWorldPosition,
                       @Out(4) Vec4 outBaseColor) {
        Int instance = constants.use().firstInstance.use().add(gl.instanceIndex).declare();
        Mat4 world = worldMatrices.use().matrices.index(instance).declare();
        IVec2 indices = instanceIndices.use().indices.index(instance).declare();
        Vec4 modelPosition = new Vec4(position, 1f).declare();
        Vec4 modelNormal = new Vec4(normal, 0f).declare();
        Vec4 modelTangent = new Vec4(tangent.xyz(), 0f).declare();
        If(skinning.use(), () -> {
            StructVar.RuntimeArray<Mat4> m = boneMatrices.use().matrices;
            Int first = indices.y();
            Mat4 skin = m.index(first.add(boneIndex.x())).mult(boneWeight.x())
                    .add(m.index(first.add(boneIndex.y())).mult(boneWeight.y()))
                    .add(m.index(first.add(boneIndex.z())).mult(boneWeight.z()))
                    .add(m.index(first.add(boneIndex.w())).mult(boneWeight.w())).declare();
            modelPosition.set(skin.mult(modelPosition));
            modelNormal.set(skin.mult(modelNormal));
            modelTangent.set(skin.mult(modelTangent));
        });
        Vec4 worldPosition = world.mult(modelPosition).declare();
        gl.clipPosition.set(constants.use().viewProjection.use().mult(worldPosition));
        outTexCoord.set(texCoord);
        outNormal.set(world.mult(modelNormal).xyz());
        outTangent.set(new Vec4(world.mult(modelTangent).xyz(), tangent.w()));
        outWorldPosition.set(worldPosition.xyz());
        outBaseColor.set(materials.use().data.index(indices.x().shiftLeft(1)));
    }

    @EntryPoint(stage = ShaderStage.Fragment)
    public void fragment(@In(0) Vec2 texCoord,
                         @In(1) Vec3 normal,
                         @In(2) Vec4 tangent,
                         @In(3) Vec3 worldPosition,
                         @In(4) Vec4 baseColor,
                         @Out(0) Vec4 fragColor) {
        fragColor.set(baseColor);
    }

    /**
     * Transforms casters into the clip space of the shadow map's camera, which the
     * {@link DrawConstants#viewProjection view projection} is set to.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.PRE_SHADOW)
    public void preShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                                @Attr(loc=5, name="boneWeight") Vec4 boneWeight) {
        Mat4 model = getModelMatrix(boneIndex, boneWeight);
        gl.clipPosition.set(constants.use().viewProjection.use().mult(model.mult(new Vec4(position, 1f))));
    }

    /**
     * Writes only depth.
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.PRE_SHADOW)
    public void preShadowFragment() {}

    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                 @Attr(loc=2, name="normal") Vec3 normal,
                                 @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                                 @Attr(loc=5, name="boneWeight") Vec4 boneWeight,
                                 @Out(0) Vec3 outWorldPosition,
                                 @Out(1) Vec3 outWorldNormal) {
        Mat4 model = getModelMatrix(boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f)).declare();
        // the same expression as the default vertex stage, so receivers meet the scene's depth
        gl.clipPosition.set(constants.use().viewProjection.use().mult(worldPosition));
        outWorldPosition.set(worldPosition.xyz());
        // only the side of the light the normal faces matters, so it need not be normalized
        outWorldNormal.set(model.mult(new Vec4(normal, 0f)).xyz());
    }

    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowFragment(@In(0) Vec3 worldPosition,
                                   @In(1) Vec3 worldNormal,
                                   @Out(0) Vec4 fragColor) {
        Int pass = constants.use().shadowPass.use();
        shadows.discardBackFace(pass, worldNormal, worldPosition);
        fragColor.set(shadows.getShadowColor(shadows.computeShadow(pass, worldPosition)));
    }

    /**
     * Gets the instance's world matrix, multiplied by its skinning matrix if the mesh is skinned.
     *
     * @return declared variable of the matrix
     */
    private Mat4 getModelMatrix(IVec4 boneIndex, Vec4 boneWeight) {
        Int instance = constants.use().firstInstance.use().add(gl.instanceIndex).declare();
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
     * @return the shadow library the post shadow entry points compute shadows with
     */
    public ShadowLibrary getShadows() {
        return shadows;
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

    public Sampler<Sampler2D> getColorMap() {
        return colorMap;
    }

    public Sampler<Sampler2D> getNormalMap() {
        return normalMap;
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

}
