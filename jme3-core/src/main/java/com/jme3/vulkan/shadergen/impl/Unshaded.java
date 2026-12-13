package com.jme3.vulkan.shadergen.impl;

import com.jme3.math.ColorRGBA;
import com.jme3.shadow.ShadowLibrary;
import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.material.experimental.UnshadedTechnique;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.*;

/**
 * Shader implementation for {@link UnshadedTechnique}: a color made from the vertex color,
 * material color and color map, each enabled by its own specialization constant, with optional
 * alpha discard and desaturation.
 * <p>
 * Nodes cast and receive shadows with the {@value ShadowLibrary#PRE_SHADOW} and
 * {@value ShadowLibrary#POST_SHADOW} entry points, computing shadows with the
 * {@link #getShadows() shadow library} and discarding the same fragments as the default
 * entry points do. Meshes have no normals, so shadows are not kept off faces turned away from the
 * light, whatever the renderer's {@link com.jme3.shadow.AbstractShadowRenderer#setRenderBackFacesShadows
 * back face shadows} setting.
 */
@ShadingLangs(glsl = 460)
public class Unshaded extends Shader {

    public static class Material extends StructVar {
        public final Field<ColorRGBA, Vec4> color = add(new Field<>(new ColorRGBA(), Vec4::new));
        public final Field<ColorRGBA, Vec4> glow = add(new Field<>(new ColorRGBA(), Vec4::new));
        public final Field<Float, Flt> alphaDiscard = add(new Field<>(0f, Flt::new));
        public final Field<Float, Flt> desaturation = add(new Field<>(0f, Flt::new));
        { setupLayout(StructLayout.std140); }
    }

    public final PushConstants<Transforms> transforms = Global.pushConstants(new Transforms());
    public final Uniform<Material> material = Global.uniform(1, 0, new Material());
    public final Storage<BoneMatrixBlock> boneMatrices = Global.storage(0, 0, new BoneMatrixBlock());

    public final Sampler<Sampler2D> colorMap = Global.sampler(1, 3, new Sampler2D());
    public final Sampler<Sampler2D> glowMap = Global.sampler(1, 4, new Sampler2D());

    public final Specialization<Bool> DISCARD_ALPHA = Global.specialization(0, False());
    public final Specialization<Bool> SKINNING = Global.specialization(1, False());
    public final Specialization<Bool> GLOWCOLOR = Global.specialization(3, False());
    public final Specialization<Bool> GLOWMAP = Global.specialization(4, False());
    public final Specialization<Bool> VERTEX_COLOR = Global.specialization(5, False());
    public final Specialization<Bool> COLOR = Global.specialization(6, False());
    public final Specialization<Bool> DESATURATE = Global.specialization(7, False());
    public final Specialization<Bool> COLORMAP = Global.specialization(8, False());

    private final ShadowLibrary shadows = new ShadowLibrary();

    public Unshaded() {
        super();
    }

    public Unshaded(String name) {
        super(name);
    }

    @EntryPoint(stage = ShaderStage.Vertex)
    public void vertex(@Attr(loc=0, name="position") Vec3 position,
                       @Attr(loc=1, name="texCoord") Vec2 texCoord,
                       @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                       @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                       @Attr(loc=4, name="color") Vec4 color,
                       @Out(0) Vec2 outTexCoord,
                       @Out(1) Vec4 outColor) {
        transformVertex(position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
        outColor.set(color);
    }

    @EntryPoint(stage = ShaderStage.Fragment)
    public void fragment(@In(0) Vec2 texCoord,
                         @In(1) Vec4 vertColor,
                         @Out(0) Vec4 fragColor) {
        Vec4 color = computeColor(texCoord, vertColor);
        If(DESATURATE.use(), () -> {
            Vec3 gray = new Vec3(new Vec3(0.2126f, 0.7152f, 0.0722f).dot(color.rgb()));
            color.rgb().set(color.rgb().mix(gray, material.use().desaturation.use()));
        });
        fragColor.set(color);
    }

    @EntryPoint(stage = ShaderStage.Vertex, tags = "glow")
    public void glowVertex(@Attr(loc=0, name="position") Vec3 position,
                           @Attr(loc=1, name="texCoord") Vec2 texCoord,
                           @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                           @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                           @Out(0) Vec2 outTexCoord) {
        transformVertex(position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
    }

    @EntryPoint(stage = ShaderStage.Fragment, tags = "glow")
    public void glow(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        Vec4 color = new Vec4(1f, 1f, 1f, 1f).declare();
        If(GLOWCOLOR.use(), () -> {
            color.multLocal(material.use().glow.use());
        });
        If(GLOWMAP.use(), () -> {
            color.multLocal(glowMap.use().sample(texCoord));
        });
        fragColor.set(color);
    }

    /**
     * Transforms casters into the clip space of the shadow map's camera, which the world view
     * projection is computed with.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.PRE_SHADOW)
    public void preShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                @Attr(loc=1, name="texCoord") Vec2 texCoord,
                                @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                                @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                                @Attr(loc=4, name="color") Vec4 color,
                                @Out(0) Vec2 outTexCoord,
                                @Out(1) Vec4 outColor) {
        transformVertex(position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
        outColor.set(color);
    }

    /**
     * Writes only depth, discarding the fragments the default fragment stage discards.
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.PRE_SHADOW)
    public void preShadowFragment(@In(0) Vec2 texCoord, @In(1) Vec4 vertColor) {
        If(DISCARD_ALPHA.use(), () -> {
            computeColor(texCoord, vertColor);
        });
    }

    /**
     * Transforms receivers as the default vertex stage does, so they meet the scene's depth, and
     * recovers their world position with the camera of the shadow pass.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                 @Attr(loc=1, name="texCoord") Vec2 texCoord,
                                 @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                                 @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                                 @Attr(loc=4, name="color") Vec4 color,
                                 @Out(0) Vec2 outTexCoord,
                                 @Out(1) Vec4 outColor,
                                 @Out(2) Vec3 outWorldPosition) {
        transformVertex(position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
        outColor.set(color);
        outWorldPosition.set(shadows.getWorldPosition(transforms.use().shadowPass.use(), gl.clipPosition));
    }

    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowFragment(@In(0) Vec2 texCoord,
                                   @In(1) Vec4 vertColor,
                                   @In(2) Vec3 worldPosition,
                                   @Out(0) Vec4 fragColor) {
        If(DISCARD_ALPHA.use(), () -> {
            computeColor(texCoord, vertColor);
        });
        fragColor.set(shadows.getShadowColor(shadows.computeShadow(transforms.use().shadowPass.use(), worldPosition)));
    }

    /**
     * @return the shadow library the post shadow entry points compute shadows with
     */
    public ShadowLibrary getShadows() {
        return shadows;
    }

    /**
     * Computes the color from the vertex color, material color and color map, each if enabled,
     * discarding the fragment if {@link #DISCARD_ALPHA} is true and its alpha is below the
     * material's threshold.
     *
     * @return declared variable of the color
     */
    private Vec4 computeColor(Vec2 texCoord, Vec4 vertColor) {
        Vec4 color = new Vec4(1f, 1f, 1f, 1f).declare();
        If(VERTEX_COLOR.use(), () -> {
            color.multLocal(vertColor);
        });
        If(COLOR.use(), () -> {
            color.multLocal(material.use().color.use());
        });
        If(COLORMAP.use(), () -> {
            color.multLocal(colorMap.use().sample(texCoord));
        });
        If(DISCARD_ALPHA.use(), () -> {
            If(color.a().lt(material.use().alphaDiscard.use()), this::Discard);
        });
        return color;
    }

    /**
     * Writes the clip space position of the vertex, skinning it first if {@link #SKINNING} is true.
     */
    private void transformVertex(Vec3 position, IVec4 boneIndex, Vec4 boneWeight) {
        Vec4 modelPosition = new Vec4(position, 1f).declare();
        If(SKINNING.use(), () -> {
            StructVar.RuntimeArray<Mat4> m = boneMatrices.use().matrices;
            Int first = transforms.use().firstBone.use();
            Mat4 skin = m.index(first.add(boneIndex.x())).mult(boneWeight.x())
                    .add(m.index(first.add(boneIndex.y())).mult(boneWeight.y()))
                    .add(m.index(first.add(boneIndex.z())).mult(boneWeight.z()))
                    .add(m.index(first.add(boneIndex.w())).mult(boneWeight.w())).declare();
            modelPosition.set(skin.mult(modelPosition));
        });
        gl.clipPosition.set(transforms.use().worldViewProjection.use().mult(modelPosition));
    }

}
