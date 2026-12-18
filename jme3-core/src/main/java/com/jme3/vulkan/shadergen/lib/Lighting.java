package com.jme3.vulkan.shadergen.lib;

import com.jme3.vulkan.shadergen.Shader;
import com.jme3.vulkan.shadergen.ShaderLogic;
import com.jme3.vulkan.shadergen.ShadingLangs;
import com.jme3.vulkan.shadergen.vars.*;

import java.util.Locale;

/**
 * PBR lighting library, ported from the {@code PBRLightingUtils} module and {@code PBR.glsllib}
 * of the PBRLighting material: a metallic/roughness Cook-Torrance BRDF with a GGX distribution,
 * Schlick fresnel and Schlick-GGX geometry term, evaluated over a {@link Surface}.
 * <p>
 * A shader reads a fragment's material into a surface, then lights it:
 * <ol>
 *     <li>{@link #createSurface} with the fragment's position, view direction and normal;</li>
 *     <li>optionally {@link #computeTangentBasis} and {@link #applyNormalMap};</li>
 *     <li>set the surface's {@link Surface#albedo() albedo}, {@link Surface#alpha() alpha},
 *     {@link Surface#roughness() roughness}, {@link Surface#metallic() metallic},
 *     {@link Surface#ao() ambient occlusion} and {@link Surface#emission() emission};</li>
 *     <li>{@link #calculatePreLightingValues} once the material is read;</li>
 *     <li>{@link #computeDirectLight} and {@link #computeAmbientLight} for each light;</li>
 *     <li>{@link #getColor} for the lit color.</li>
 * </ol>
 * The library declares no globals, so it reads no lights itself: the shader passes each light in.
 * <p>
 * Light probes are not supported yet. Ambient lights stand in for a probe of a uniformly colored
 * environment, lighting surfaces with the same split of diffuse and specular as a probe would.
 */
@ShadingLangs(glsl = 460)
public class Lighting extends Shader {

    private static final String FUNCTIONS = "jme_pbrLightingFunctions";

    /**
     * The surface of a fragment being lit: its geometry, material and the light gathered so far,
     * as the {@code PBRSurface} struct of the PBRLighting material holds them.
     */
    public static class Surface extends AbstractVar<Surface> {

        public static final String TYPE = "jme_PBRSurface";

        public Surface(String exp) {
            super(TYPE, exp);
        }

        @Override
        public Surface create(String exp) {
            return new Surface(exp);
        }

        private String member(String name) {
            return exp + '.' + name;
        }

        /**
         * @return world position of the fragment
         */
        public Vec3 position() {
            return new Vec3(member("position"));
        }

        /**
         * @return normalized direction from the fragment to the camera
         */
        public Vec3 viewDir() {
            return new Vec3(member("viewDir"));
        }

        /**
         * @return normalized interpolated vertex normal
         */
        public Vec3 geometryNormal() {
            return new Vec3(member("geometryNormal"));
        }

        /**
         * @return normalized shading normal, the geometry normal unless a normal map was applied
         */
        public Vec3 normal() {
            return new Vec3(member("normal"));
        }

        public Vec3 albedo() {
            return new Vec3(member("albedo"));
        }

        public Flt alpha() {
            return new Flt(member("alpha"));
        }

        /**
         * @return light emitted by the surface, added to the lit color
         */
        public Vec3 emission() {
            return new Vec3(member("emission"));
        }

        /**
         * @return ambient occlusion, which only the red channel of is used
         */
        public Vec3 ao() {
            return new Vec3(member("ao"));
        }

        /**
         * @return perceptual roughness, from 0 (smooth) to 1 (rough)
         */
        public Flt roughness() {
            return new Flt(member("roughness"));
        }

        /**
         * @return metalness, from 0 (dielectric) to 1 (metal)
         */
        public Flt metallic() {
            return new Flt(member("metallic"));
        }

        /**
         * @return light reflected from direct lights so far
         */
        public Vec3 directLightContribution() {
            return new Vec3(member("directLightContribution"));
        }

        /**
         * @return light reflected from the environment (ambient lights) so far
         */
        public Vec3 envLightContribution() {
            return new Vec3(member("envLightContribution"));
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
        use();
        return new Surface(fmt("jme_pbrCreateSurface(%s,%s,%s)", position, viewDir, geometryNormal)).declare();
    }

    /**
     * Builds the surface's tangent space basis from {@code tangent} and its geometry normal, which
     * {@link #applyNormalMap} needs. Does nothing if the tangent is degenerate, e.g. zero because
     * the mesh has no tangents.
     *
     * @param surface surface
     * @param tangent interpolated vertex tangent (xyz) and handedness (w)
     */
    public void computeTangentBasis(Surface surface, Vec4 tangent) {
        use();
        logic.add(fmt("jme_pbrTangentBasis(%s,%s);", surface, tangent));
    }

    /**
     * Perturbs the surface's normal by a normal map sample, if the surface has a tangent basis.
     *
     * @param surface surface
     * @param normalSample sample of the normal map
     * @param normalType -1 for DirectX style normal maps, 1 for OpenGL style ones
     */
    public void applyNormalMap(Surface surface, Vec4 normalSample, Flt normalType) {
        use();
        logic.add(fmt("jme_pbrApplyNormalMap(%s,%s,%s);", surface, normalSample, normalType));
    }

    /**
     * Derives the values lighting needs from the surface's material. Called once the material is
     * read, before any light is computed.
     *
     * @param surface surface
     */
    public void calculatePreLightingValues(Surface surface) {
        use();
        logic.add(fmt("jme_pbrPreLighting(%s);", surface));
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
    public void computeDirectLight(Surface surface, Int type, Vec3 color, Vec3 position, Flt radius, Vec3 direction,
                                   Flt cosInner, Flt cosOuter, Bool specularAA, Flt sigma, Flt kappa) {
        use();
        logic.add(fmt("jme_pbrDirectLight(%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s);", surface, type, color, position,
                radius, direction, cosInner, cosOuter, specularAA, sigma, kappa));
    }

    /**
     * Adds the light an ambient light reflects off the surface, as a light probe of a uniformly
     * colored environment would: diffuse irradiance and an approximation of prefiltered specular,
     * occluded by the surface's ambient occlusion.
     *
     * @param surface surface
     * @param color color of the ambient light
     */
    public void computeAmbientLight(Surface surface, Vec3 color) {
        use();
        logic.add(fmt("jme_pbrAmbientLight(%s,%s);", surface, color));
    }

    /**
     * @param surface lit surface
     * @return expression of the lit color: the light reflected off the surface plus the light it
     *         emits, with the surface's alpha
     */
    public Vec4 getColor(Surface surface) {
        use();
        return new Vec4(fmt("jme_pbrColor(%s)", surface));
    }

    private static String fmt(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }

    /**
     * Imports this library into the shader stage being generated, declaring its functions there
     * once. The library declares no globals, so it may be used by any number of shaders.
     */
    private void use() {
        ShaderLogic current = ShaderLogic.get();
        if (current == null) {
            throw new IllegalStateException("No shader stage is being generated.");
        }
        if (logic != current) {
            compileAsLibrary(current.getSource());
        }
        if (!logic.startBlock(FUNCTIONS)) {
            return;
        }
        StringBuilder g = new StringBuilder();
        g.append("const float JME_PBR_PI=3.14159265358979323846264;");
        // internal GGX stability floor, keeping very sharp lobes from reaching pathological peaks
        g.append("const float JME_PBR_MIN_GGX_ALPHA=0.0064;");
        g.append("struct ").append(Surface.TYPE).append("{")
                .append("vec3 position;vec3 viewDir;vec3 geometryNormal;vec3 normal;")
                .append("mat3 tbnMat;bool hasTangents;")
                .append("vec3 albedo;float alpha;vec3 emission;vec3 ao;float roughness;float metallic;")
                .append("vec3 diffuseColor;vec3 specularColor;vec3 fZero;float NdotV;")
                .append("vec3 directLightContribution;vec3 envLightContribution;};");
        // PBR.glsllib
        g.append("vec3 jme_pbrFresnelSchlick(float vh,vec3 f0){")
                .append("float f=pow(2.0,(-5.55473*vh-6.98316)*vh);return mix(f0,vec3(1.0),f);}");
        // geometric specular anti-aliasing, see "Improved Geometric Specular Antialiasing" (Tokuyoshi and Kaplanyan)
        g.append("float jme_pbrSpecularAA(vec3 n,float alpha,float sigma,float kappa){")
                .append("vec3 du=dFdx(n);vec3 dv=dFdy(n);float variance=sigma*sigma*(dot(du,du)+dot(dv,dv));")
                .append("return sqrt(alpha*alpha+min(kappa,variance));}");
        // Cook-Torrance microfacet BRDF, see Karis, "Real Shading in Unreal Engine 4"
        g.append("void jme_pbrBrdf(vec3 n,vec3 h,vec3 l,vec3 v,vec3 lightColor,vec3 f0,float alpha,float ndotv,")
                .append("out vec3 outDiffuse,out vec3 outSpecular){")
                .append("alpha=max(alpha,JME_PBR_MIN_GGX_ALPHA);")
                .append("float ndotl=max(dot(n,l),0.0);float ndoth=max(dot(n,h),0.0);float hdotv=max(dot(v,h),0.0);")
                // GGX normal distribution
                .append("float a2=alpha*alpha;float sum=ndoth*ndoth*(a2-1.0)+1.0;float d=a2/(JME_PBR_PI*sum*sum);")
                .append("vec3 fresnel=jme_pbrFresnelSchlick(hdotv,f0);")
                // Lambert diffuse with a fresnel based energy split; the caller multiplies it by
                // the diffuse color, which holds the metallic workflow's (1 - metallic) factor
                .append("outDiffuse=vec3(ndotl/JME_PBR_PI)*lightColor*(vec3(1.0)-fresnel);")
                // UE4's optimized Schlick-GGX geometry term, k = alpha / 2
                .append("float k=alpha*0.5;")
                .append("float gv=ndotv+sqrt((ndotv-ndotv*k)*ndotv+k);float gl=ndotl+sqrt((ndotl-ndotl*k)*ndotl+k);")
                .append("float g=1.0/max(gv*gl,0.01);")
                .append("outSpecular=vec3(d*g*ndotl)*fresnel*lightColor;}");
        g.append("vec3 jme_pbrIntegrateBRDFApprox(vec3 specular,float roughness,float nov){")
                .append("const vec4 c0=vec4(-1.0,-0.0275,-0.572,0.022);const vec4 c1=vec4(1.0,0.0425,1.04,-0.04);")
                .append("vec4 r=roughness*c0+c1;float a004=min(r.x*r.x,exp2(-9.28*nov))*r.x+r.y;")
                .append("vec2 ab=vec2(-1.04,1.04)*a004+r.zw;return specular*ab.x+ab.y;}");
        g.append("float jme_pbrSpecularAO(float ao,float roughness,float nov){")
                .append("return clamp(pow(nov+ao,exp2(-16.0*roughness-1.0))-1.0+ao,0.0,1.0);}");
        // PBRLightingUtils
        g.append(Surface.TYPE).append(" jme_pbrCreateSurface(vec3 position,vec3 viewDir,vec3 geometryNormal){")
                .append(Surface.TYPE).append(" s;s.position=position;s.viewDir=viewDir;")
                .append("s.geometryNormal=normalize(geometryNormal);s.normal=s.geometryNormal;")
                .append("s.tbnMat=mat3(1.0);s.hasTangents=false;")
                .append("s.albedo=vec3(1.0);s.alpha=1.0;s.emission=vec3(0.0);s.ao=vec3(1.0);")
                .append("s.roughness=1.0;s.metallic=0.0;")
                .append("s.diffuseColor=vec3(1.0);s.specularColor=vec3(0.04);s.fZero=vec3(0.04);s.NdotV=1.0;")
                .append("s.directLightContribution=vec3(0.0);s.envLightContribution=vec3(0.0);return s;}");
        g.append("void jme_pbrTangentBasis(inout ").append(Surface.TYPE).append(" s,vec4 tangent){")
                .append("vec3 n=s.geometryNormal;vec3 t=tangent.xyz-n*dot(tangent.xyz,n);float t2=dot(t,t);")
                .append("if(t2>1e-8){t*=inversesqrt(t2);vec3 b=cross(n,t);float b2=dot(b,b);")
                .append("if(b2>1e-8){b*=tangent.w*inversesqrt(b2);s.tbnMat=mat3(t,b,n);s.hasTangents=true;}}}");
        g.append("void jme_pbrApplyNormalMap(inout ").append(Surface.TYPE).append(" s,vec4 normalHeight,float normalType){")
                .append("if(s.hasTangents){")
                .append("vec3 n=normalize(normalHeight.xyz*vec3(2.0,normalType*2.0,2.0)-vec3(1.0,normalType,1.0));")
                .append("s.normal=normalize(s.tbnMat*n);}}");
        g.append("void jme_pbrPreLighting(inout ").append(Surface.TYPE).append(" s){")
                .append("s.roughness=clamp(s.roughness,1e-4,1.0);s.metallic=clamp(s.metallic,0.0,1.0);")
                .append("s.NdotV=clamp(abs(dot(s.normal,s.viewDir)),0.001,1.0);")
                // 0.04 is the standard base reflectance of dielectrics, as in Khronos' PBR specification
                .append("s.specularColor=(0.04-0.04*s.metallic)+s.albedo*s.metallic;")
                .append("s.diffuseColor=s.albedo-s.albedo*s.metallic;")
                .append("s.fZero=mix(vec3(0.04),s.albedo,s.metallic);}");
        g.append("void jme_pbrDirectLight(inout ").append(Surface.TYPE).append(" s,int type,vec3 color,vec3 position,")
                .append("float radius,vec3 direction,float cosInner,float cosOuter,bool specularAA,float sigma,float kappa){")
                .append("vec3 l;float fallOff=1.0;")
                .append("if(type==0){l=-direction;}else{")
                .append("vec3 v=position-s.position;float dist=length(v);float clamped=max(dist,0.00001);l=v/clamped;")
                // inverse square falloff, windowed to reach zero at the light's radius
                .append("fallOff=clamp(1.0-pow(dist/radius,4.0),0.0,1.0)/(clamped*clamped);")
                .append("if(type==2){fallOff*=clamp((dot(-l,direction)-cosOuter)/max(cosInner-cosOuter,0.0001),0.0,1.0);}}")
                .append("vec3 h=normalize(l+s.viewDir);float alpha=s.roughness*s.roughness;")
                .append("if(specularAA){alpha=jme_pbrSpecularAA(s.normal,alpha,sigma,kappa);}")
                .append("vec3 diffuse;vec3 specular;")
                .append("jme_pbrBrdf(s.normal,h,l,s.viewDir,color,s.fZero,alpha,s.NdotV,diffuse,specular);")
                .append("s.directLightContribution+=(s.diffuseColor*diffuse+specular)*fallOff;}");
        // a light probe's contribution, from renderProbe, for an environment of a single color
        g.append("void jme_pbrAmbientLight(inout ").append(Surface.TYPE).append(" s,vec3 color){")
                .append("vec3 indirectDiffuse=color*s.diffuseColor;")
                .append("vec3 indirectSpecular=color*jme_pbrIntegrateBRDFApprox(s.specularColor,s.roughness,s.NdotV);")
                .append("float diffuseAO=clamp(s.ao.r,0.0,1.0);")
                .append("float specularAO=jme_pbrSpecularAO(diffuseAO,s.roughness,s.NdotV);")
                .append("s.envLightContribution+=indirectDiffuse*diffuseAO+indirectSpecular*specularAO;}");
        g.append("vec4 jme_pbrColor(").append(Surface.TYPE).append(" s){")
                .append("return vec4(s.directLightContribution+s.envLightContribution+s.emission,s.alpha);}");
        logic.add(g.toString());
        logic.endBlock();
    }

}
