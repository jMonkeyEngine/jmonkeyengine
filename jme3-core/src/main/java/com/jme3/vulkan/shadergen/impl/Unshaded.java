package com.jme3.vulkan.shadergen.impl;

import com.jme3.math.ColorRGBA;
import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.material.experimental.UnshadedTechnique;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

import java.util.function.Supplier;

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
    public static class Material extends StructVar {
        public final Field<ColorRGBA, Vec4> color = add(new Field<>(new ColorRGBA(), Vec4::new));
        public final Field<ColorRGBA, Vec4> glow = add(new Field<>(new ColorRGBA(), Vec4::new));
        public final Field<Float, Flt> alphaDiscard = add(new Field<>(0f, Flt::new));
        public final Field<Float, Flt> desaturation = add(new Field<>(0f, Flt::new));
        { setupLayout(StructLayout.std430); }
    }

    /**
     * Every material, indexed by {@link #materialIndex material index}.
     */
    public static class MaterialBlock extends StructVar {
        public final RuntimeStructArray<Material> materials = add(new RuntimeStructArray<>(new Material()));
        { setupLayout(StructLayout.std430); }
    }

    private final Storage<MaterialBlock> materials = Global.storage(INSTANCE_SET, new MaterialBlock());

    public final Sampler<Sampler2D> colorMap = Global.sampler(1, new Sampler2D());
    public final Sampler<Sampler2D> glowMap = Global.sampler(1, new Sampler2D());

    public final Specialization<Bool> DISCARD_ALPHA = Global.specialization(False());
    public final Specialization<Bool> GLOWCOLOR = Global.specialization(False());
    public final Specialization<Bool> GLOWMAP = Global.specialization(False());
    public final Specialization<Bool> VERTEX_COLOR = Global.specialization(False());
    public final Specialization<Bool> COLOR = Global.specialization(False());
    public final Specialization<Bool> DESATURATE = Global.specialization(False());
    public final Specialization<Bool> COLORMAP = Global.specialization(False());

    public Unshaded() {
        this("default");
    }

    /**
     * @param name tag of the entry points to compile
     */
    public Unshaded(String name) {
        super(name);
    }

    /**
     * @param name tag of the entry points to compile
     * @param constants creates the struct of the values pushed before each draw, for subclasses
     *                  pushing more values
     * @see InstancedShader#InstancedShader(String, Supplier)
     */
    protected Unshaded(String name, Supplier<? extends DrawConstants> constants) {
        super(name, constants);
    }

    @EntryPoint(stage = ShaderStage.Vertex)
    public void vertex(@Attr(loc=0, name="position") Vec3 position,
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

    @EntryPoint(stage = ShaderStage.Fragment)
    public void fragment(@In(0) Vec2 texCoord,
                         @In(1) Vec4 vertColor,
                         @In(2) Int material,
                         @Out(0) Vec4 fragColor) {
        Vec4 color = computeColor(texCoord, vertColor, material);
        If(DESATURATE.use(), () -> {
            Vec3 gray = new Vec3(new Vec3(0.2126f, 0.7152f, 0.0722f).dot(color.rgb()));
            color.rgb().set(color.rgb().mix(gray, material(material).desaturation.use()));
        });
        fragColor.set(color);
    }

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

    @EntryPoint(stage = ShaderStage.Fragment, tags = "glow")
    public void glow(@In(0) Vec2 texCoord, @In(1) Int material, @Out(0) Vec4 fragColor) {
        Vec4 color = new Vec4(1f, 1f, 1f, 1f).declare();
        If(GLOWCOLOR.use(), () -> {
            color.multLocal(material(material).glow.use());
        });
        If(GLOWMAP.use(), () -> {
            color.multLocal(glowMap.use().sample(texCoord));
        });
        fragColor.set(color);
    }

    /**
     * Transforms vertices as the default vertex stage does, so they meet its depth.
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
     * @param index index of the material, passed on from the vertex stage
     * @return the material at {@code index} of the material buffer
     */
    protected Material material(Int index) {
        return materials.use().materials.index(index);
    }

    /**
     * Computes the color from the vertex color, material color and color map, each if enabled,
     * discarding the fragment if {@link #DISCARD_ALPHA} is true and its alpha is below the
     * material's threshold.
     *
     * @return declared variable of the color
     */
    protected Vec4 computeColor(Vec2 texCoord, Vec4 vertColor, Int material) {
        Vec4 color = new Vec4(1f, 1f, 1f, 1f).declare();
        If(VERTEX_COLOR.use(), () -> {
            color.multLocal(vertColor);
        });
        If(COLOR.use(), () -> {
            color.multLocal(material(material).color.use());
        });
        If(COLORMAP.use(), () -> {
            color.multLocal(colorMap.use().sample(texCoord));
        });
        If(DISCARD_ALPHA.use(), () -> {
            If(color.a().lt(material(material).alphaDiscard.use()), this::Discard);
        });
        return color;
    }

    /**
     * Writes the clip space position of the vertex, skinning it first if the mesh is skinned.
     *
     * @return declared variable of the vertex's world position
     */
    protected Vec4 transformVertex(Int instance, Vec3 position, IVec4 boneIndex, Vec4 boneWeight) {
        Mat4 model = modelMatrix(instance, boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f)).declare();
        gl.clipPosition.set(viewProjection().mult(worldPosition));
        return worldPosition;
    }

}
