package com.jme3.vulkan.shadergen.impl;

import com.jme3.math.ColorRGBA;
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
 * Meshes are drawn instanced, reading each instance's transform and bones as
 * {@link InstancedShader} describes, and its {@link Material} from the
 * {@link #getMaterials() material buffer}, which {@link PBRTechnique} writes with the same struct.
 * <p>
 * Nodes cast and receive shadows with the {@value ShadowLibrary#PRE_SHADOW} and
 * {@value ShadowLibrary#POST_SHADOW} entry points, which read instances the same way and compute
 * shadows with the {@link #getShadows() shadow library}.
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

    private final ShadowLibrary shadows = new ShadowLibrary();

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
     * Transforms casters into the clip space of the shadow map's camera, which the
     * {@link DrawConstants#viewProjection view projection} is set to.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.PRE_SHADOW)
    public void preShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                                @Attr(loc=5, name="boneWeight") Vec4 boneWeight) {
        Mat4 model = modelMatrix(instance(), boneIndex, boneWeight);
        gl.clipPosition.set(viewProjection().mult(model.mult(new Vec4(position, 1f))));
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
        Mat4 model = modelMatrix(instance(), boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f)).declare();
        // the same expression as the default vertex stage, so receivers meet the scene's depth
        gl.clipPosition.set(viewProjection().mult(worldPosition));
        outWorldPosition.set(worldPosition.xyz());
        // only the side of the light the normal faces matters, so it need not be normalized
        outWorldNormal.set(model.mult(new Vec4(normal, 0f)).xyz());
    }

    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowFragment(@In(0) Vec3 worldPosition,
                                   @In(1) Vec3 worldNormal,
                                   @Out(0) Vec4 fragColor) {
        Int pass = shadowPass();
        shadows.discardBackFace(pass, worldNormal, worldPosition);
        fragColor.set(shadows.getShadowColor(shadows.computeShadow(pass, worldPosition)));
    }

    /**
     * @return the shadow library the post shadow entry points compute shadows with
     */
    public ShadowLibrary getShadows() {
        return shadows;
    }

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
