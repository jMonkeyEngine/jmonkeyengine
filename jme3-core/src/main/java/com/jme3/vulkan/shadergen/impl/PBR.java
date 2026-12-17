package com.jme3.vulkan.shadergen.impl;

import com.jme3.math.ColorRGBA;
import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.material.experimental.PBRTechnique;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

import java.util.function.Supplier;

/**
 * Shader implementation for {@link PBRTechnique}: flat base color, metallic, and roughness, with
 * an optional normal map. Lighting is not implemented yet, so fragments are given the base color.
 * <p>
 * Meshes are drawn instanced, reading each instance's transform and bones as
 * {@link InstancedShader} describes, and its {@link Material} from the
 * {@link #getMaterials() material buffer}, which {@link PBRTechnique} writes with the same struct.
 * <p>
 * The {@value #DEPTH} entry points render only depth, transforming vertices exactly as the default
 * ones do. Effects add entry points of their own by extending this shader.
 */
@ShadingLangs(glsl = 460)
public class PBR extends InstancedShader {

    /**
     * A node's material, both as declared in the shader and as written by the technique.
     */
    public static class Material extends StructVar {
        public final Field<ColorRGBA, Vec4> baseColor = add(new Field<>(new ColorRGBA(), Vec4::new));
        public final Field<Float, Flt> metallic = add(new Field<>(0f, Flt::new));
        public final Field<Float, Flt> roughness = add(new Field<>(0f, Flt::new));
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
    private final Sampler<Sampler2D> colorMap = Global.sampler(1, new Sampler2D());
    private final Sampler<Sampler2D> normalMap = Global.sampler(1, new Sampler2D());

    public PBR() {
        this("default");
    }

    /**
     * @param name tag of the entry points to compile
     */
    public PBR(String name) {
        super(name);
    }

    /**
     * @param name tag of the entry points to compile
     * @param constants creates the struct of the values pushed before each draw, for subclasses
     *                  pushing more values
     * @see InstancedShader#InstancedShader(String, Supplier)
     */
    protected PBR(String name, Supplier<? extends DrawConstants> constants) {
        super(name, constants);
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
        Int instance = instance();
        Mat4 model = modelMatrix(instance, boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f)).declare();
        gl.clipPosition.set(viewProjection().mult(worldPosition));
        outTexCoord.set(texCoord);
        outNormal.set(model.mult(new Vec4(normal, 0f)).xyz());
        outTangent.set(new Vec4(model.mult(new Vec4(tangent.xyz(), 0f)).xyz(), tangent.w()));
        outWorldPosition.set(worldPosition.xyz());
        outBaseColor.set(materials.use().materials.index(materialIndex(instance)).baseColor.use());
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
     * Transforms vertices into the clip space of the {@link DrawConstants#viewProjection view
     * projection}, with the same expression as the default vertex stage, so they meet its depth.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = DEPTH)
    public void depthVertex(@Attr(loc=0, name="position") Vec3 position,
                                @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                                @Attr(loc=5, name="boneWeight") Vec4 boneWeight) {
        Mat4 model = modelMatrix(instance(), boneIndex, boneWeight);
        gl.clipPosition.set(viewProjection().mult(model.mult(new Vec4(position, 1f))));
    }

    /**
     * Writes only depth.
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = DEPTH)
    public void depthFragment() {}

    @Override
    public Storage<MaterialBlock> getMaterials() {
        return materials;
    }

    public Sampler<Sampler2D> getColorMap() {
        return colorMap;
    }

    public Sampler<Sampler2D> getNormalMap() {
        return normalMap;
    }

}
