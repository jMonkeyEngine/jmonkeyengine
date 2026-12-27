package com.jme3.material.lib;

import com.jme3.light.Light;
import com.jme3.math.FastMath;
import com.jme3.shader.In;
import com.jme3.shader.Out;
import com.jme3.shader.Shader;
import com.jme3.shader.ShadingLangs;
import com.jme3.shader.vars.*;
import com.jme3.shader.struct.StructVar;

/**
 * PBR lighting library, ported from the {@code PBRLightingUtils} module and {@code PBR.glsllib}
 * of the PBRLighting material: a metallic/roughness Cook-Torrance BRDF with a GGX distribution,
 * Schlick fresnel and Schlick-GGX geometry term, evaluated over a {@link Surface}.
 * <p>
 * A shader reads a fragment's material into a surface, then lights it:
 * <ol>
 *     <li>{@link #createSurface} with the fragment's position, view direction and normal;</li>
 *     <li>optionally {@link #computeTangentBasis} and {@link #applyNormalMap};</li>
 *     <li>set the surface's {@link Surface#albedo albedo}, {@link Surface#alpha alpha},
 *     {@link Surface#roughness roughness}, {@link Surface#metallic metallic},
 *     {@link Surface#ao ambient occlusion} and {@link Surface#emission emission};</li>
 *     <li>{@link #calculatePreLightingValues} once the material is read;</li>
 *     <li>{@link #computeDirectLight} and {@link #computeAmbientLight} for each light;</li>
 *     <li>{@link #getColor} for the lit color.</li>
 * </ol>
 * Each GLSL function is one public method, which both generates the function's body and calls
 * it: it starts with {@code if (calling()) return call(this::name, ...);}, which declares the
 * function in the stage the first time it is called and returns the call, and otherwise goes on
 * to generate the body, returning the function's result, if any.
 * <p>
 * The library declares no globals, so it reads no lights itself: the shader passes each light in.
 * <p>
 * Light probes are not supported yet. Ambient lights stand in for a probe of a uniformly colored
 * environment, lighting surfaces with the same split of diffuse and specular as a probe would.
 */
@ShadingLangs(glsl = 460)
public class Lighting extends Shader {

    /**
     * Internal GGX stability floor, keeping very sharp lobes from reaching pathological peaks.
     */
    private static final float MIN_GGX_ALPHA = 0.0064f;
    /**
     * Standard base reflectance of dielectrics, as in Khronos' PBR specification.
     */
    private static final float DIELECTRIC_F0 = 0.04f;

    /**
     * The surface of a fragment being lit: its geometry, material and the light gathered so far,
     * as the {@code PBRSurface} struct of the PBRLighting material holds them. Its struct type is
     * declared in the stage the first time a surface is.
     */
    public static class Surface extends StructVar {

        /**
         * World position of the fragment.
         */
        public final Vec3 position = member("position", Vec3::new);
        /**
         * Normalized direction from the fragment to the camera.
         */
        public final Vec3 viewDir = member("viewDir", Vec3::new);
        /**
         * Normalized interpolated vertex normal.
         */
        public final Vec3 geometryNormal = member("geometryNormal", Vec3::new);
        /**
         * Normalized shading normal, the geometry normal unless a normal map was applied.
         */
        public final Vec3 normal = member("normal", Vec3::new);
        /**
         * Tangent space basis, valid only if {@link #hasTangents}.
         */
        private final Mat3 tbnMat = member("tbnMat", Mat3::new);
        private final Bool hasTangents = member("hasTangents", Bool::new);
        public final Vec3 albedo = member("albedo", Vec3::new);
        public final Flt alpha = member("alpha", Flt::new);
        /**
         * Light emitted by the surface, added to the lit color.
         */
        public final Vec3 emission = member("emission", Vec3::new);
        /**
         * Ambient occlusion, which only the red channel of is used.
         */
        public final Vec3 ao = member("ao", Vec3::new);
        /**
         * Perceptual roughness, from 0 (smooth) to 1 (rough).
         */
        public final Flt roughness = member("roughness", Flt::new);
        /**
         * Metalness, from 0 (dielectric) to 1 (metal).
         */
        public final Flt metallic = member("metallic", Flt::new);
        /**
         * Albedo scaled down by metalness, which diffuse light is multiplied by.
         */
        private final Vec3 diffuseColor = member("diffuseColor", Vec3::new);
        private final Vec3 specularColor = member("specularColor", Vec3::new);
        /**
         * Reflectance at normal incidence.
         */
        private final Vec3 fZero = member("fZero", Vec3::new);
        /**
         * Clamped cosine between the normal and the view direction.
         */
        private final Flt NdotV = member("NdotV", Flt::new);
        /**
         * Light reflected from direct lights so far.
         */
        public final Vec3 directLightContribution = member("directLightContribution", Vec3::new);
        /**
         * Light reflected from the environment (ambient lights) so far.
         */
        public final Vec3 envLightContribution = member("envLightContribution", Vec3::new);

        /**
         * Creates a surface under a new name, to {@link #declareUninitialized() declare}.
         */
        public Surface() {}

        /**
         * @param exp expression of a surface
         */
        public Surface(String exp) {
            super(exp);
        }

        @Override
        public Surface declare() {
            return (Surface)super.declare();
        }

    }

    /**
     * Declares a surface at {@code position}, seen along {@code viewDir}, with default material
     * values: white, opaque, fully rough, dielectric and unoccluded, emitting no light.
     *
     * @param position world position of the fragment
     * @param viewDir normalized direction from the fragment to the camera
     * @param geometryNormal interpolated vertex normal, which need not be normalized
     * @return declared surface variable
     */
    public Surface createSurface(Vec3 position, Vec3 viewDir, Vec3 geometryNormal) {
        if (calling()) return call(this::createSurface, position, viewDir, geometryNormal).declare();
        Surface s = new Surface().declareUninitialized();
        s.position.set(position);
        s.viewDir.set(viewDir);
        s.geometryNormal.set(geometryNormal.normalize());
        s.normal.set(s.geometryNormal);
        s.tbnMat.set(new Mat3(1f));
        s.hasTangents.set(False());
        s.albedo.set(new Vec3(Float(1f)));
        s.alpha.set(Float(1f));
        s.emission.set(new Vec3());
        s.ao.set(new Vec3(Float(1f)));
        s.roughness.set(Float(1f));
        s.metallic.set(Float(0f));
        s.diffuseColor.set(new Vec3(Float(1f)));
        s.specularColor.set(new Vec3(Float(DIELECTRIC_F0)));
        s.fZero.set(new Vec3(Float(DIELECTRIC_F0)));
        s.NdotV.set(Float(1f));
        s.directLightContribution.set(new Vec3());
        s.envLightContribution.set(new Vec3());
        return s;
    }

    /**
     * Builds the surface's tangent space basis from {@code tangent} and its geometry normal, which
     * {@link #applyNormalMap} needs. Does nothing if the tangent is degenerate, e.g. zero because
     * the mesh has no tangents.
     *
     * @param surface surface
     * @param tangent interpolated vertex tangent (xyz) and handedness (w)
     */
    public void computeTangentBasis(@In @Out Surface surface, Vec4 tangent) {
        if (calling()) {
            call(this::computeTangentBasis, surface, tangent);
            return;
        }
        Vec3 n = surface.geometryNormal.declare();
        // Gram-Schmidt: the tangent's part perpendicular to the normal
        Vec3 t = tangent.xyz().sub(n.mult(tangent.xyz().dot(n))).declare();
        Flt t2 = t.dot(t).declare();
        If(t2.gt(1e-8f), () -> {
            t.set(t.mult(math.inversesqrt(t2)));
            Vec3 b = n.cross(t).declare();
            Flt b2 = b.dot(b).declare();
            If(b2.gt(1e-8f), () -> {
                b.set(b.mult(tangent.w().mult(math.inversesqrt(b2))));
                surface.tbnMat.set(new Mat3(t, b, n));
                surface.hasTangents.set(True());
            });
        });
    }

    /**
     * Perturbs the surface's normal by a normal map sample, if the surface has a tangent basis.
     *
     * @param surface surface
     * @param normalSample sample of the normal map
     * @param normalType -1 for DirectX style normal maps, 1 for OpenGL style ones
     */
    public void applyNormalMap(@In @Out Surface surface, Vec4 normalSample, Flt normalType) {
        if (calling()) {
            call(this::applyNormalMap, surface, normalSample, normalType);
            return;
        }
        If(surface.hasTangents, () -> {
            // from [0, 1] to [-1, 1], flipping green for DirectX style maps
            Vec3 scale = new Vec3(Float(2f), normalType.times(2f), Float(2f));
            Vec3 offset = new Vec3(Float(1f), normalType, Float(1f));
            Vec3 n = normalSample.xyz().mult(scale).sub(offset).normalize();
            surface.normal.set(surface.tbnMat.mult(n).normalize());
        });
    }

    /**
     * Derives the values lighting needs from the surface's material. Called once the material is
     * read, before any light is computed.
     *
     * @param surface surface
     */
    public void calculatePreLightingValues(@In @Out Surface surface) {
        if (calling()) {
            call(this::calculatePreLightingValues, surface);
            return;
        }
        surface.roughness.set(math.clamp(surface.roughness, Float(1e-4f), Float(1f)));
        surface.metallic.set(math.clamp(surface.metallic, Float(0f), Float(1f)));
        surface.NdotV.set(math.clamp(math.abs(surface.normal.dot(surface.viewDir)), Float(0.001f), Float(1f)));
        Flt dielectric = Float(DIELECTRIC_F0).sub(surface.metallic.times(DIELECTRIC_F0));
        surface.specularColor.set(new Vec3(dielectric).add(surface.albedo.mult(surface.metallic)));
        surface.diffuseColor.set(surface.albedo.sub(surface.albedo.mult(surface.metallic)));
        surface.fZero.set(new Vec3(Float(DIELECTRIC_F0)).mix(surface.albedo, surface.metallic));
    }

    /**
     * Adds the light a directional, point or spot light reflects off the surface.
     *
     * @param surface surface
     * @param type {@link com.jme3.light.Light.Type#getId() type id} of the light: directional,
     *             point or spot
     * @param color color of the light
     * @param position world position of a point or spot light
     * @param radius distance at which a point or spot light's attenuation reaches zero
     * @param direction normalized direction of a directional or spot light
     * @param cosInner cosine of a spot light's inner angle, inside which it is not attenuated
     * @param cosOuter cosine of a spot light's outer angle, outside which it is fully attenuated
     * @param specularAA true to widen specular highlights where normals change quickly across
     *                   the screen, keeping them from aliasing
     * @param sigma screen space variance of specular anti-aliasing
     * @param kappa threshold of specular anti-aliasing
     */
    public void computeDirectLight(@In @Out Surface surface, Int type, Vec3 color, Vec3 position, Flt radius,
                                   Vec3 direction, Flt cosInner, Flt cosOuter, Bool specularAA, Flt sigma, Flt kappa) {
        if (calling()) {
            call(this::computeDirectLight, surface, type, color, position, radius, direction,
                    cosInner, cosOuter, specularAA, sigma, kappa);
            return;
        }
        Vec3 l = new Vec3().declare();
        Flt fallOff = Float(1f).declare();
        If(type.eq(Light.Type.Directional.getId()), () -> {
            l.set(direction.negate());
        }).Else(() -> {
            Vec3 v = position.sub(surface.position).declare();
            Flt dist = v.length().declare();
            Flt clamped = math.max(dist, Float(0.00001f)).declare();
            l.set(v.div(clamped));
            // inverse square falloff, windowed to reach zero at the light's radius
            Flt window = math.clamp(Float(1f).sub(math.pow(dist.div(radius), Float(4f))), Float(0f), Float(1f));
            fallOff.set(window.div(clamped.mult(clamped)));
            If(type.eq(Light.Type.Spot.getId()), () -> {
                Flt cone = l.negate().dot(direction).sub(cosOuter).div(math.max(cosInner.sub(cosOuter), Float(0.0001f)));
                fallOff.multLocal(math.clamp(cone, Float(0f), Float(1f)));
            });
        });
        Vec3 h = l.add(surface.viewDir).normalize().declare();
        Flt alpha = surface.roughness.mult(surface.roughness).declare();
        If(specularAA, () -> {
            alpha.set(specularAA(surface.normal, alpha, sigma, kappa));
        });
        Vec3 diffuse = new Vec3().declare();
        Vec3 specular = new Vec3().declare();
        brdf(surface.normal, h, l, surface.viewDir, color, surface.fZero, alpha, surface.NdotV, diffuse, specular);
        surface.directLightContribution.addLocal(surface.diffuseColor.mult(diffuse).add(specular).mult(fallOff));
    }

    /**
     * Adds the light an ambient light reflects off the surface, as a light probe of a uniformly
     * colored environment would: diffuse irradiance and an approximation of prefiltered specular,
     * occluded by the surface's ambient occlusion.
     *
     * @param surface surface
     * @param color color of the ambient light
     */
    public void computeAmbientLight(@In @Out Surface surface, Vec3 color) {
        if (calling()) {
            call(this::computeAmbientLight, surface, color);
            return;
        }
        Vec3 indirectDiffuse = color.mult(surface.diffuseColor).declare();
        Vec3 indirectSpecular = color.mult(integrateBRDFApprox(surface.specularColor, surface.roughness, surface.NdotV)).declare();
        Flt diffuseAO = math.clamp(surface.ao.r(), Float(0f), Float(1f)).declare();
        Flt specularAO = specularAO(diffuseAO, surface.roughness, surface.NdotV).declare();
        surface.envLightContribution.addLocal(indirectDiffuse.mult(diffuseAO).add(indirectSpecular.mult(specularAO)));
    }

    /**
     * @param surface lit surface
     * @return expression of the lit color: the light reflected off the surface plus the light it
     *         emits, with the surface's alpha
     */
    public Vec4 getColor(Surface surface) {
        if (calling()) return call(this::getColor, surface);
        return new Vec4(surface.directLightContribution.add(surface.envLightContribution).add(surface.emission), surface.alpha);
    }

    /**
     * Schlick's approximation of fresnel reflectance, with UE4's spherical gaussian exponent.
     *
     * @param vh cosine between the view direction and the half vector
     * @param f0 reflectance at normal incidence
     * @return reflectance
     */
    public Vec3 fresnelSchlick(Flt vh, Vec3 f0) {
        if (calling()) return call(this::fresnelSchlick, vh, f0);
        Flt f = math.pow(Float(2f), vh.times(-5.55473f).minus(6.98316f).mult(vh)).declare();
        return f0.mix(new Vec3(Float(1f)), f);
    }

    /**
     * Geometric specular anti-aliasing, see "Improved Geometric Specular Antialiasing" (Tokuyoshi
     * and Kaplanyan): widens {@code alpha} where {@code n} changes quickly across the screen.
     * Fragment stages only.
     *
     * @param n normal
     * @param alpha GGX alpha, the square of perceptual roughness
     * @param sigma screen space variance
     * @param kappa threshold
     * @return widened alpha
     */
    public Flt specularAA(Vec3 n, Flt alpha, Flt sigma, Flt kappa) {
        if (calling()) return call(this::specularAA, n, alpha, sigma, kappa);
        Vec3 du = n.dFdx().declare();
        Vec3 dv = n.dFdy().declare();
        Flt variance = sigma.mult(sigma).mult(du.dot(du).add(dv.dot(dv))).declare();
        return math.sqrt(alpha.mult(alpha).add(math.min(kappa, variance)));
    }

    /**
     * Cook-Torrance microfacet BRDF, see Karis, "Real Shading in Unreal Engine 4": a GGX normal
     * distribution, Schlick fresnel and UE4's optimized Schlick-GGX geometry term.
     *
     * @param n normal
     * @param h half vector between {@code l} and {@code v}
     * @param l direction to the light
     * @param v direction to the camera
     * @param lightColor color of the light
     * @param f0 reflectance at normal incidence
     * @param alpha GGX alpha, the square of perceptual roughness
     * @param ndotv cosine between {@code n} and {@code v}
     * @param outDiffuse receives the diffuse light, to multiply by the diffuse color
     * @param outSpecular receives the specular light
     */
    public void brdf(Vec3 n, Vec3 h, Vec3 l, Vec3 v, Vec3 lightColor, Vec3 f0, Flt alpha, Flt ndotv,
                     @Out Vec3 outDiffuse, @Out Vec3 outSpecular) {
        if (calling()) {
            call(this::brdf, n, h, l, v, lightColor, f0, alpha, ndotv, outDiffuse, outSpecular);
            return;
        }
        Flt a = math.max(alpha, Float(MIN_GGX_ALPHA)).declare();
        Flt ndotl = math.max(n.dot(l), Float(0f)).declare();
        Flt ndoth = math.max(n.dot(h), Float(0f)).declare();
        Flt hdotv = math.max(v.dot(h), Float(0f)).declare();
        // GGX normal distribution
        Flt a2 = a.mult(a).declare();
        Flt sum = ndoth.mult(ndoth).mult(a2.minus(1f)).plus(1f).declare();
        Flt distribution = a2.div(sum.mult(sum).times(FastMath.PI)).declare();
        Vec3 fresnel = fresnelSchlick(hdotv, f0).declare();
        // Lambert diffuse with a fresnel based energy split; the caller multiplies it by the
        // diffuse color, which holds the metallic workflow's (1 - metallic) factor
        outDiffuse.set(lightColor.mult(ndotl.div(FastMath.PI)).mult(new Vec3(Float(1f)).sub(fresnel)));
        // UE4's optimized Schlick-GGX geometry term, k = alpha / 2
        Flt k = a.times(0.5f).declare();
        Flt geomV = ndotv.add(math.sqrt(ndotv.sub(ndotv.mult(k)).mult(ndotv).add(k))).declare();
        Flt geomL = ndotl.add(math.sqrt(ndotl.sub(ndotl.mult(k)).mult(ndotl).add(k))).declare();
        Flt geometry = Float(1f).div(math.max(geomV.mult(geomL), Float(0.01f))).declare();
        outSpecular.set(fresnel.mult(distribution.mult(geometry).mult(ndotl)).mult(lightColor));
    }

    /**
     * Karis' analytic approximation of the split-sum environment BRDF, from "Physically Based
     * Shading on Mobile".
     *
     * @param specular specular color
     * @param roughness perceptual roughness
     * @param nov cosine between the normal and the view direction
     * @return specular color scaled and biased by the environment BRDF
     */
    public Vec3 integrateBRDFApprox(Vec3 specular, Flt roughness, Flt nov) {
        if (calling()) return call(this::integrateBRDFApprox, specular, roughness, nov);
        Vec4 c0 = new Vec4(-1f, -0.0275f, -0.572f, 0.022f);
        Vec4 c1 = new Vec4(1f, 0.0425f, 1.04f, -0.04f);
        Vec4 r = c0.mult(roughness).add(c1).declare();
        Flt a004 = math.min(r.x().mult(r.x()), math.exp2(nov.times(-9.28f))).mult(r.x()).add(r.y()).declare();
        Vec2 ab = new Vec2(-1.04f, 1.04f).mult(a004).add(r.swizzle('z', 'w')).declare();
        return specular.mult(ab.x()).add(new Vec3(ab.y()));
    }

    /**
     * Lagarde's specular occlusion, from "Moving Frostbite to Physically Based Rendering".
     *
     * @param ao ambient occlusion
     * @param roughness perceptual roughness
     * @param nov cosine between the normal and the view direction
     * @return specular occlusion
     */
    public Flt specularAO(Flt ao, Flt roughness, Flt nov) {
        if (calling()) return call(this::specularAO, ao, roughness, nov);
        Flt exponent = math.exp2(roughness.times(-16f).minus(1f));
        return math.clamp(math.pow(nov.add(ao), exponent).minus(1f).add(ao), Float(0f), Float(1f));
    }

    /**
     * Example of a Java method representing a GLSL function. Called from shader code, it calls
     * itself reflectively through {@link #call}, which generates its body by invoking it again,
     * when {@link #calling()} is false.
     *
     * @param arg1
     * @param arg2
     * @param arg3
     * @return
     */
    public Vec4 functionExample(@In @Out Flt arg1, @Out Vec2 arg2, @In Int arg3) {
        if (calling()) return call(this::functionExample, arg1, arg2, arg3);
        // do something
        arg2.x(1f);
        arg2.y(2f);
        return new Vec4(arg1, arg2.x(), arg2.y(), arg3.flt());
    }

}
