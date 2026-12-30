package com.jme3.material.unshaded;

import com.jme3.material.InstancedShader;
import com.jme3.shader.*;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std430Struct;
import com.jme3.shader.ShaderStage;
import com.jme3.mesh.CommonAttributes;

import static com.jme3.shader.struct.ShaderStructs.*;

/**
 * Shader implementation for {@link UnshadedTechnique}: a color made from the vertex color,
 * material color and color map, each enabled by its own specialization constant, with optional
 * alpha discard and desaturation.
 * <p>
 * Meshes are drawn instanced, reading each instance's transform and bones as
 * {@link InstancedShader} describes, and its {@link Material} from the
 * {@link #getMaterials() material buffer}, which {@link UnshadedTechnique} writes with the same
 * struct. The vertex stages pass the material's index on to the fragment stages.
 * <p>
 * The {@value #DEPTH} entry points render only depth, transforming vertices exactly as the default
 * ones do and discarding the same fragments. Effects add entry points of their own by extending
 * this shader, with the protected helpers computing the color and transforming vertices.
 */
@ShadingLangs(glsl = 460)
public class Unshaded extends InstancedShader {

    /**
     * A node's material, both as declared in the shader and as written by the technique.
     */
    public static class Material extends Std430Struct {
        /** Color, multiplied in if {@link #COLOR} is true. */
        public final ColorField color = add(new ColorField());
        /** Glow color, used if {@link #GLOWCOLOR} is true. */
        public final ColorField glow = add(new ColorField());
        /** Alpha below which fragments are discarded, if {@link #DISCARD_ALPHA} is true. */
        public final FloatField alphaDiscard = add(new FloatField());
        /** Amount the color is desaturated, from 0 to 1, if {@link #DESATURATE} is true. */
        public final FloatField desaturation = add(new FloatField());
    }

    /**
     * Every material, indexed by {@link #materialIndex material index}.
     */
    public static class MaterialBlock extends Std430Struct {
        /** Materials, indexed by material index. */
        public final RuntimeArrayField<Material> materials = add(new RuntimeArrayField<>(new Material()));
    }

    private final Storage<MaterialBlock> materials = Global.storage(INSTANCE_SET, new MaterialBlock());

    /** Color texture. */
    public final Sampler<Sampler2D> colorMap = Global.sampler(1, new Sampler2D());
    /** Glow texture. */
    public final Sampler<Sampler2D> glowMap = Global.sampler(1, new Sampler2D());

    /** True to discard fragments whose alpha is below the material's alpha discard threshold. */
    public final Specialization<Bool> DISCARD_ALPHA = Global.specialization(False());
    /** True to multiply the glow by the material's glow color. */
    public final Specialization<Bool> GLOWCOLOR = Global.specialization(False());
    /** True to multiply the glow by the {@link #glowMap glow map}. */
    public final Specialization<Bool> GLOWMAP = Global.specialization(False());
    /** True to multiply the color by the vertex color. */
    public final Specialization<Bool> VERTEX_COLOR = Global.specialization(False());
    /** True to multiply the color by the material's color. */
    public final Specialization<Bool> COLOR = Global.specialization(False());
    /** True to desaturate the color. */
    public final Specialization<Bool> DESATURATE = Global.specialization(False());
    /** True to multiply the color by the {@link #colorMap color map}. */
    public final Specialization<Bool> COLORMAP = Global.specialization(False());

    /**
     * Creates an unshaded.
     */
    public Unshaded() {
        this("default");
    }

    /**
     * Creates a shader.
     *
     * @param name tag of the entry points to compile
     */
    public Unshaded(String name) {
        super(name);
    }

    /**
     * Transforms vertices into clip space, skinning them first if the mesh is skinned.
     *
     * @param position model space position
     * @param texCoord texture coordinate
     * @param boneIndex bone indices
     * @param boneWeight bone weights
     * @param color vertex color
     * @param outTexCoord texture coordinate passed on
     * @param outColor vertex color passed on
     * @param outMaterial material index passed on
     */
    @EntryPoint(stage = ShaderStage.Vertex)
    public void vertex(@Attr(loc=0, name=CommonAttributes.position) Vec3 position,
                       @Attr(loc=1, name="texCoord") Vec2 texCoord,
                       @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                       @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                       @Attr(loc=4, name="color") Vec4 color,
                       @Out(0) Vec2 outTexCoord,
                       @Out(1) Vec4 outColor,
                       @Out(2) Int outMaterial) {
        Int instance = instance();
        transformVertex(instance, position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
        outColor.set(color);
        outMaterial.set(materialIndex(instance));
    }

    /**
     * Computes the fragment color, desaturating it if enabled.
     *
     * @param texCoord texture coordinate
     * @param vertColor vertex color
     * @param material material index
     * @param fragColor resulting color
     */
    @EntryPoint(stage = ShaderStage.Fragment)
    public void fragment(@In(0) Vec2 texCoord,
                         @In(1) Vec4 vertColor,
                         @In(2) Int material,
                         @Out(0) Vec4 fragColor) {
        Vec4 color = computeColor(texCoord, vertColor, material);
        If(DESATURATE.use(), () -> {
            Vec3 gray = new Vec3(new Vec3(0.2126f, 0.7152f, 0.0722f).dot(color.rgb()));
            color.rgb().set(color.rgb().mix(gray, var(material(material).desaturation)));
        });
        fragColor.set(color);
    }

    /**
     * Transforms vertices for the glow pass.
     *
     * @param position model space position
     * @param texCoord texture coordinate
     * @param boneIndex bone indices
     * @param boneWeight bone weights
     * @param outTexCoord texture coordinate passed on
     * @param outMaterial material index passed on
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = "glow")
    public void glowVertex(@Attr(loc=0, name="position") Vec3 position,
                           @Attr(loc=1, name="texCoord") Vec2 texCoord,
                           @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                           @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                           @Out(0) Vec2 outTexCoord,
                           @Out(1) Int outMaterial) {
        Int instance = instance();
        transformVertex(instance, position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
        outMaterial.set(materialIndex(instance));
    }

    /**
     * Computes the glow color.
     *
     * @param texCoord texture coordinate
     * @param material material index
     * @param fragColor resulting glow
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = "glow")
    public void glow(@In(0) Vec2 texCoord, @In(1) Int material, @Out(0) Vec4 fragColor) {
        Vec4 color = new Vec4(1f, 1f, 1f, 1f);
        If(GLOWCOLOR.use(), () -> {
            color.multLocal(var(material(material).glow));
        });
        If(GLOWMAP.use(), () -> {
            color.multLocal(glowMap.use().sample(texCoord));
        });
        fragColor.set(color);
    }

    /**
     * Transforms vertices as the default vertex stage does, so they meet its depth.
     *
     * @param position model space position
     * @param texCoord texture coordinate
     * @param boneIndex bone indices
     * @param boneWeight bone weights
     * @param color vertex color
     * @param outTexCoord texture coordinate passed on
     * @param outColor vertex color passed on
     * @param outMaterial material index passed on
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = DEPTH)
    public void depthVertex(@Attr(loc=0, name="position") Vec3 position,
                                @Attr(loc=1, name="texCoord") Vec2 texCoord,
                                @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                                @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                                @Attr(loc=4, name="color") Vec4 color,
                                @Out(0) Vec2 outTexCoord,
                                @Out(1) Vec4 outColor,
                                @Out(2) Int outMaterial) {
        vertex(position, texCoord, boneIndex, boneWeight, color, outTexCoord, outColor, outMaterial);
    }

    /**
     * Writes only depth, discarding the fragments the default fragment stage discards.
     *
     * @param texCoord texture coordinate
     * @param vertColor vertex color
     * @param material material index
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = DEPTH)
    public void depthFragment(@In(0) Vec2 texCoord, @In(1) Vec4 vertColor, @In(2) Int material) {
        If(DISCARD_ALPHA.use(), () -> {
            computeColor(texCoord, vertColor, material);
        });
    }

    @Override
    public Storage<MaterialBlock> getMaterials() {
        return materials;
    }

    /**
     * Returns a material.
     *
     * @param index index of the material, passed on from the vertex stage
     * @return the material at {@code index} of the material buffer
     */
    protected Material material(Int index) {
        return index(materials.use().materials, index);
    }

    /**
     * Computes the color from the vertex color, material color and color map, each if enabled,
     * discarding the fragment if {@link #DISCARD_ALPHA} is true and its alpha is below the
     * material's threshold.
     *
     * @param texCoord texture coordinate, only read if {@link #COLORMAP} is true
     * @param vertColor vertex color, only read if {@link #VERTEX_COLOR} is true
     * @param material index of the material, passed on from the vertex stage
     * @return expression of the color
     */
    protected Vec4 computeColor(Vec2 texCoord, Vec4 vertColor, Int material) {
        if (calling()) return call(this::computeColor, texCoord, vertColor, material);
        Vec4 color = new Vec4(1f, 1f, 1f, 1f);
        If(VERTEX_COLOR.use(), () -> {
            color.multLocal(vertColor);
        });
        If(COLOR.use(), () -> {
            color.multLocal(var(material(material).color));
        });
        If(COLORMAP.use(), () -> {
            color.multLocal(colorMap.use().sample(texCoord));
        });
        If(DISCARD_ALPHA.use(), () -> {
            If(color.a().lt(var(material(material).alphaDiscard)), this::Discard);
        });
        return color;
    }

    /**
     * Writes the clip space position of the vertex, skinning it first if the mesh is skinned.
     * Vertex stages only.
     *
     * @param instance index of the instance
     * @param position model space position of the vertex
     * @param boneIndex indices of the vertex's bones, relative to the instance's first bone
     * @param boneWeight weights of the vertex's bones
     * @return expression of the vertex's world position
     */
    protected Vec4 transformVertex(Int instance, Vec3 position, IVec4 boneIndex, Vec4 boneWeight) {
        if (calling()) return call(this::transformVertex, instance, position, boneIndex, boneWeight);
        Mat4 model = modelMatrix(instance, boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f));
        gl.clipPosition.set(viewProjection().mult(worldPosition));
        return worldPosition;
    }

}
