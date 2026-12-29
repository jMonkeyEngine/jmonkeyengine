package com.jme3.material;

import com.jme3.shader.*;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std140Struct;
import com.jme3.util.struct.Std430Struct;
import com.jme3.shader.struct.ShaderStructs;

import static com.jme3.shader.struct.ShaderStructs.*;

/**
 * Base of shaders drawn instanced by an {@link InstancedTechnique}. Everything that differs
 * between the instances of a draw is read from storage buffers in set {@value #INSTANCE_SET} by
 * instance index, which is {@link DrawConstants#firstInstance} plus the index within the draw:
 * <ul>
 *     <li>the instance's {@link #getWorldMatrices() world matrix},</li>
 *     <li>the {@link #getInstanceIndices() indices} of its material and first bone matrix,</li>
 *     <li>its material, in the {@link #getMaterials() material buffer} of the implementation:
 *     a storage buffer in set {@value #INSTANCE_SET} holding a runtime array of the
 *     implementation's material struct, which it indexes with {@link #materialIndex},</li>
 *     <li>and, if the {@link #getSkinning() skinning} constant is true, its bone matrices in the
 *     {@link #getBoneMatrices() bone matrix buffer}.</li>
 * </ul>
 * Subclasses write their entry points with the protected helpers, e.g. {@link #instance()},
 * {@link #modelMatrix} and {@link #materialIndex}.
 * <p>
 * The values pushed before each draw are a {@link DrawConstants}. Shaders reading more push
 * constants extend it with fields of their own, and override {@link #getPushConstants()} to
 * return push constants of the extended struct, which the technique also
 * {@link #createConstants() creates} its values from.
 */
public abstract class InstancedShader extends Shader {

    /**
     * Descriptor set of the instance, material and bone matrix buffers.
     */
    public static final int INSTANCE_SET = 0;
    /**
     * Tag of the entry points rendering only depth, e.g. for a depth prepass or a shadow map. They
     * must transform vertices with the same expression as the default entry points, so the depth
     * they write meets the depth those write.
     */
    public static final String DEPTH = "depth";

    /**
     * Values shared by every instance of a draw. Subclasses may add fields after these.
     */
    public static class DrawConstants extends Std140Struct {
        /** View projection matrix of the draw. */
        public final Mat4Field viewProjection = add(new Mat4Field());
        /**
         * Index of the draw's first instance in the instance buffers. Pushed rather than given as
         * the draw's first instance, since OpenGL does not add that to the instance index.
         */
        public final IntField firstInstance = add(new IntField());
        /**
         * World location of the camera rendering the draw, e.g. for lighting.
         */
        public final Vec3Field cameraPosition = add(new Vec3Field());
    }

    /**
     * World matrix of each instance.
     */
    public static class WorldMatrixBlock extends Std430Struct {
        /** World matrices, indexed by instance. */
        public final RuntimeArrayField<Mat4Field> matrices = add(new RuntimeArrayField<>(new Mat4Field()));
    }

    /**
     * Per instance: x is the index of the instance's material, y the index of its first bone
     * matrix (only read if the mesh is skinned).
     */
    public static class InstanceIndexBlock extends Std430Struct {
        /** Index pairs, indexed by instance. */
        public final RuntimeArrayField<Vec2iField> indices = add(new RuntimeArrayField<>(new Vec2iField()));
    }

    private final PushConstants<DrawConstants> constants = Global.pushConstants(new DrawConstants());
    private final Storage<WorldMatrixBlock> worldMatrices = Global.storage(INSTANCE_SET, new WorldMatrixBlock());
    private final Storage<InstanceIndexBlock> instanceIndices = Global.storage(INSTANCE_SET, new InstanceIndexBlock());
    private final Storage<BoneMatrixBlock> boneMatrices = Global.storage(INSTANCE_SET, new BoneMatrixBlock());
    private final Specialization<Bool> skinning = Global.specialization(False());

    /**
     * Creates a shader.
     *
     * @param name tag of the entry points to compile
     */
    protected InstancedShader(String name) {
        super(name);
    }

    /**
     * Gets the index of the instance being drawn in the instance buffers. Vertex stages only.
     *
     * @return expression of the instance index
     */
    protected Int instance() {
        if (calling()) return call(this::instance);
        return getPushConstants().use().firstInstance.var().add(gl.instanceIndex);
    }

    /**
     * Declares the matrix transforming the instance's vertices from model to world space: its
     * world matrix, multiplied by its skinning matrix if {@link #getSkinning() skinning} is true.
     * Stages that must produce the same depth should all transform positions with this matrix.
     *
     * @param instance index of the instance
     * @param boneIndex indices of the vertex's bones, relative to the instance's first bone
     * @param boneWeight weights of the vertex's bones
     * @return expression of the matrix
     */
    protected Mat4 modelMatrix(Int instance, IVec4 boneIndex, Vec4 boneWeight) {
        if (calling()) return call(this::modelMatrix, instance, boneIndex, boneWeight);
        Mat4 model = new Mat4(var(index(worldMatrices.use().matrices, instance)));
        If(skinning.use(), () -> {
            RuntimeArrayField<Std430Struct.Mat4Field> m = boneMatrices.use().matrices;
            Int first = var(index(instanceIndices.use().indices, instance)).y();
            Mat4 skin = var(index(m, first.add(boneIndex.x()))).mult(boneWeight.x())
                    .add(var(index(m, first.add(boneIndex.y()))).mult(boneWeight.y()))
                    .add(var(index(m, first.add(boneIndex.z()))).mult(boneWeight.z()))
                    .add(var(index(m, first.add(boneIndex.w()))).mult(boneWeight.w()));
            model.set(model.mult(skin));
        });
        return model;
    }

    /**
     * Gets the index of the instance's material in the {@link #getMaterials() material buffer},
     * which is the slot the technique's material pipe gave the instance's node.
     *
     * @param instance index of the instance
     * @return index of the instance's material
     */
    protected Int materialIndex(Int instance) {
        if (calling()) return call(this::materialIndex, instance);
        return var(index(instanceIndices.use().indices, instance)).x();
    }

    /**
     * Returns the camera position.
     *
     * @return the world location of the camera rendering the draw
     */
    protected Vec3 cameraPosition() {
        if (calling()) return call(this::cameraPosition);
        return var(getPushConstants().use().cameraPosition);
    }

    /**
     * Returns the view projection matrix.
     *
     * @return the view projection matrix shared by the draw's instances
     */
    protected Mat4 viewProjection() {
        if (calling()) return call(this::viewProjection);
        return var(getPushConstants().use().viewProjection);
    }

    /**
     * Gets the push constants, which are of {@link DrawConstants} by default. Subclasses pushing
     * more values override this to return push constants of their own subclass of
     * {@link DrawConstants}, narrowing the return type to it.
     *
     * @return the push constants
     */
    @Override
    public PushConstants<? extends DrawConstants> getPushConstants() {
        return constants;
    }

    /**
     * Creates a struct of the values pushed before each draw, of the same class and layout as the
     * struct of the shader's {@link #getPushConstants() push constants}, for a technique to write
     * them with. The struct class needs a no-arg constructor.
     *
     * @return new, unbound struct
     */
    public DrawConstants createConstants() {
        return ShaderStructs.newInstance(getPushConstants().getValue());
    }

    /**
     * Returns the world matrices.
     *
     * @return world matrices
     */
    public Storage<WorldMatrixBlock> getWorldMatrices() {
        return worldMatrices;
    }

    /**
     * Returns the instance indices.
     *
     * @return instance indices
     */
    public Storage<InstanceIndexBlock> getInstanceIndices() {
        return instanceIndices;
    }

    /**
     * Gets the storage buffer of every material, declared by the implementation in set
     * {@value #INSTANCE_SET}. Its block holds a runtime array of the implementation's material
     * struct, laid out std430, which the technique writes with the same struct.
     *
     * @return the material buffer
     */
    public abstract Storage<?> getMaterials();

    /**
     * Returns the bone matrices.
     *
     * @return bone matrices
     */
    public Storage<BoneMatrixBlock> getBoneMatrices() {
        return boneMatrices;
    }

    /**
     * Returns the skinning constant.
     *
     * @return specialization constant that is true if vertices are skinned
     */
    public Specialization<Bool> getSkinning() {
        return skinning;
    }

}
