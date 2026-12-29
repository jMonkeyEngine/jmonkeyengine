package com.jme3.material.pbr;

import com.jme3.light.Light;
import com.jme3.light.PackedLightBuffer;
import com.jme3.material.InstancedShader;
import com.jme3.shader.*;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std430Struct;
import com.jme3.shader.ShaderStage;
import com.jme3.material.lib.Lighting;

import static com.jme3.shader.struct.ShaderStructs.*;

/**
 * Shader implementation for {@link PBRTechnique}, ported from the PBRLighting material: a
 * metallic/roughness PBR material with an optional base color map, normal map, packed
 * metallic/roughness map and emission, lit by every light of a {@link PackedLightBuffer} with the
 * {@link Lighting} library.
 * <p>
 * Meshes are drawn instanced, reading each instance's transform and bones as
 * {@link InstancedShader} describes, and its {@link Material} from the
 * {@link #getMaterials() material buffer}, which {@link PBRTechnique} writes with the same struct.
 * The lights are read from the {@link #getLights() light buffer}, in set {@value #INSTANCE_SET}.
 * <p>
 * Unlike the PBRLighting material, this shader does not support light probes, spec/gloss
 * materials, parallax, light maps, fog or sun exposure yet. Ambient lights light the surface as a
 * probe of a uniformly colored environment would, rather than scaling the probes.
 * <p>
 * The {@value #DEPTH} entry points render only depth, transforming vertices exactly as the default
 * ones do. Effects add entry points of their own by extending this shader.
 */
@ShadingLangs(glsl = 460)
public class PBR extends InstancedShader {

    /**
     * Descriptor set of the material textures.
     */
    public static final int TEXTURE_SET = 1;

    /**
     * Sigma of specular anti-aliasing, the PBRLighting material's default.
     */
    private static final float SPECULAR_AA_SIGMA = 1f;
    /**
     * Kappa of specular anti-aliasing, the PBRLighting material's default.
     */
    private static final float SPECULAR_AA_KAPPA = 0.18f;

    /**
     * A node's material, both as declared in the shader and as written by the technique.
     */
    public static class Material extends Std430Struct {
        /** Base color. */
        public final ColorField baseColor = add(new ColorField());
        /**
         * Emitted color, only read if {@link #EMISSIVE} is true.
         */
        public final ColorField emissive = add(new ColorField());
        /** Metallic factor. */
        public final FloatField metallic = add(new FloatField());
        /** Roughness factor. */
        public final FloatField roughness = add(new FloatField());
        /** Exponent applied to the emissive alpha. */
        public final FloatField emissivePower = add(new FloatField());
        /** Multiplier of the emitted light. */
        public final FloatField emissiveIntensity = add(new FloatField());
        /**
         * Alpha below which fragments are discarded, only read if {@link #DISCARD_ALPHA} is true.
         */
        public final FloatField alphaDiscard = add(new FloatField());
        /**
         * -1 for DirectX style normal maps, 1 for OpenGL style ones.
         */
        public final FloatField normalType = add(new FloatField());
    }

    /**
     * Every material, indexed by {@link #materialIndex material index}.
     */
    public static class MaterialBlock extends Std430Struct {
        /** Materials, indexed by material index. */
        public final RuntimeArrayField<Material> materials = add(new RuntimeArrayField<>(new Material()));
    }

    private final Storage<MaterialBlock> materials = Global.storage(INSTANCE_SET, new MaterialBlock());
    private final Storage<PackedLightBuffer.Block> lights = Global.storage(INSTANCE_SET, new PackedLightBuffer.Block());
    private final Lighting lighting = new Lighting();

    /** Base color texture. */
    public final Sampler<Sampler2D> baseColorMap = Global.sampler(TEXTURE_SET, new Sampler2D());
    /** Normal map. */
    public final Sampler<Sampler2D> normalMap = Global.sampler(TEXTURE_SET, new Sampler2D());
    /** Metallic and roughness texture. */
    public final Sampler<Sampler2D> metallicRoughnessMap = Global.sampler(TEXTURE_SET, new Sampler2D());
    /** Emissive texture. */
    public final Sampler<Sampler2D> emissiveMap = Global.sampler(TEXTURE_SET, new Sampler2D());

    /** True to multiply the base color by the vertex color. */
    public final Specialization<Bool> VERTEX_COLOR = Global.specialization(False());
    /** True to multiply the base color by the {@link #baseColorMap base color map}. */
    public final Specialization<Bool> BASECOLORMAP = Global.specialization(False());
    /** True to apply the {@link #normalMap normal map}. */
    public final Specialization<Bool> NORMALMAP = Global.specialization(False());
    /**
     * True to scale roughness and metallic by the green and blue channels of the
     * {@link #metallicRoughnessMap metallic/roughness map}.
     */
    public final Specialization<Bool> METALLICROUGHNESSMAP = Global.specialization(False());
    /** True to emit the material's emissive color. */
    public final Specialization<Bool> EMISSIVE = Global.specialization(False());
    /** True to emit the {@link #emissiveMap emissive map}'s color. */
    public final Specialization<Bool> EMISSIVEMAP = Global.specialization(False());
    /** True to discard fragments whose alpha is below the material's alpha discard threshold. */
    public final Specialization<Bool> DISCARD_ALPHA = Global.specialization(False());
    /**
     * True to widen specular highlights where normals change quickly across the screen, keeping
     * them from aliasing. On by default, as in the PBRLighting material.
     */
    public final Specialization<Bool> SPECULAR_AA = Global.specialization(True());

    /**
     * Creates a pbr.
     */
    public PBR() {
        this("default");
    }

    /**
     * Creates a shader.
     *
     * @param name tag of the entry points to compile
     */
    public PBR(String name) {
        super(name);
    }

    /**
     * Transforms vertices into clip space, skinning them first if the mesh is skinned. The
     * normal, tangent, and position passed on are in world space.
     *
     * @param position model space position
     * @param texCoord texture coordinate
     * @param normal model space normal
     * @param tangent model space tangent, with the handedness in w
     * @param boneIndex bone indices
     * @param boneWeight bone weights
     * @param color vertex color
     * @param outTexCoord texture coordinate passed on
     * @param outNormal world space normal passed on
     * @param outTangent world space tangent passed on
     * @param outWorldPosition world space position passed on
     * @param outColor vertex color passed on
     * @param outMaterial material index passed on
     */
    @EntryPoint(stage = ShaderStage.Vertex)
    public void vertex(@Attr(loc=0, name="position") Vec3 position,
                       @Attr(loc=1, name="texCoord") Vec2 texCoord,
                       @Attr(loc=2, name="normal") Vec3 normal,
                       @Attr(loc=3, name="tangent") Vec4 tangent,
                       @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                       @Attr(loc=5, name="boneWeight") Vec4 boneWeight,
                       @Attr(loc=6, name="color") Vec4 color,
                       @Out(0) Vec2 outTexCoord,
                       @Out(1) Vec3 outNormal,
                       @Out(2) Vec4 outTangent,
                       @Out(3) Vec3 outWorldPosition,
                       @Out(4) Vec4 outColor,
                       @Out(5) Int outMaterial) {
        Int instance = instance();
        Mat4 model = modelMatrix(instance, boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f));
        gl.clipPosition.set(viewProjection().mult(worldPosition));
        outTexCoord.set(texCoord);
        outNormal.set(model.mult(new Vec4(normal, 0f)).xyz());
        outTangent.set(new Vec4(model.mult(new Vec4(tangent.xyz(), 0f)).xyz(), tangent.w()));
        outWorldPosition.set(worldPosition.xyz());
        outColor.set(color);
        outMaterial.set(materialIndex(instance));
    }

    /**
     * Lights the fragment's surface with every light of the light buffer.
     *
     * @param texCoord texture coordinate
     * @param normal world space normal
     * @param tangent world space tangent
     * @param worldPosition world space position
     * @param vertColor vertex color
     * @param material material index
     * @param fragColor lit color
     */
    @EntryPoint(stage = ShaderStage.Fragment)
    public void fragment(@In(0) Vec2 texCoord,
                         @In(1) Vec3 normal,
                         @In(2) Vec4 tangent,
                         @In(3) Vec3 worldPosition,
                         @In(4) Vec4 vertColor,
                         @In(5) Int material,
                         @Out(0) Vec4 fragColor) {
        Lighting.Surface surface = readSurface(texCoord, normal, tangent, worldPosition, vertColor, material);
        computeLights(surface);
        fragColor.set(lighting.getColor(surface));
    }

    /**
     * Transforms vertices into the clip space of the {@link DrawConstants#viewProjection view
     * projection}, with the same expression as the default vertex stage, so they meet its depth.
     *
     * @param position model space position
     * @param boneIndex bone indices
     * @param boneWeight bone weights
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

    /**
     * Declares the fragment's surface and reads its material into it, as the PBRLighting
     * material's {@code PBRLightingUtils_readPBRSurface} does, discarding the fragment if
     * {@link #DISCARD_ALPHA} is true and its alpha is below the material's threshold. The values
     * lighting needs are calculated from the material once it is read.
     *
     * @param texCoord texture coordinate
     * @param normal interpolated world normal
     * @param tangent interpolated world tangent and handedness
     * @param worldPosition world position of the fragment
     * @param vertColor vertex color, only read if {@link #VERTEX_COLOR} is true
     * @param material index of the material, passed on from the vertex stage
     * @return declared surface, ready to be lit
     */
    protected Lighting.Surface readSurface(Vec2 texCoord, Vec3 normal, Vec4 tangent, Vec3 worldPosition,
                                           Vec4 vertColor, Int material) {
        if (calling()) return call(this::readSurface, texCoord, normal, tangent, worldPosition, vertColor, material);
        Material m = material(material);
        Vec3 viewDir = cameraPosition().sub(worldPosition).normalize();
        Lighting.Surface surface = lighting.createSurface(worldPosition, viewDir, normal);

        Vec4 baseColor = new Vec4(var(m.baseColor));
        If(VERTEX_COLOR.use(), () -> {
            baseColor.multLocal(vertColor);
        });
        If(BASECOLORMAP.use(), () -> {
            baseColor.multLocal(baseColorMap.use().sample(texCoord));
        });
        If(DISCARD_ALPHA.use(), () -> {
            If(baseColor.a().lt(var(m.alphaDiscard)), this::Discard);
        });
        surface.albedo.set(baseColor.rgb());
        surface.alpha.set(baseColor.a());

        surface.roughness.set(math.max(var(m.roughness), Float(1e-4f)));
        surface.metallic.set(math.max(var(m.metallic), Float(0f)));
        If(METALLICROUGHNESSMAP.use(), () -> {
            // ambient occlusion in red, roughness in green, metallic in blue
            Vec4 mr = metallicRoughnessMap.use().sample(texCoord);
            surface.roughness.multLocal(mr.g());
            surface.metallic.multLocal(mr.b());
        });

        If(NORMALMAP.use(), () -> {
            lighting.computeTangentBasis(surface, tangent);
            lighting.applyNormalMap(surface, normalMap.use().sample(texCoord), var(m.normalType));
        });

        If(EMISSIVE.use().or(EMISSIVEMAP.use()), () -> {
            Vec4 emissive = new Vec4(1f, 1f, 1f, 1f);
            If(EMISSIVE.use(), () -> {
                emissive.multLocal(var(m.emissive));
            });
            If(EMISSIVEMAP.use(), () -> {
                emissive.multLocal(emissiveMap.use().sample(texCoord));
            });
            Flt scale = math.pow(emissive.a(), var(m.emissivePower)).mult(var(m.emissiveIntensity));
            surface.emission.set(emissive.rgb().mult(new Vec3(scale)));
        });

        lighting.calculatePreLightingValues(surface);
        return surface;
    }

    /**
     * Adds the light of every light in the light buffer to {@code surface}.
     *
     * @param surface surface to light, whose material is read
     */
    protected void computeLights(@In @Out Lighting.Surface surface) {
        if (calling()) {
            call(this::computeLights, surface);
            return;
        }
        PackedLightBuffer.Block l = lights.use();
        For(0, l.count(), i -> {
            Int type = l.type(i);
            If(type.eq(Light.Type.Ambient.getId()), () -> {
                lighting.computeAmbientLight(surface, l.color(i));
            }).Else(() -> {
                lighting.computeDirectLight(surface, type, l.color(i), l.position(i), l.radius(i), l.direction(i),
                        l.cosInnerAngle(i), l.cosOuterAngle(i), SPECULAR_AA.use(),
                        Float(SPECULAR_AA_SIGMA), Float(SPECULAR_AA_KAPPA));
            });
        });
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

    @Override
    public Storage<MaterialBlock> getMaterials() {
        return materials;
    }

    /**
     * Gets the storage buffer of every light, laid out as a {@link PackedLightBuffer}.
     *
     * @return the light buffer
     */
    public Storage<PackedLightBuffer.Block> getLights() {
        return lights;
    }

}
