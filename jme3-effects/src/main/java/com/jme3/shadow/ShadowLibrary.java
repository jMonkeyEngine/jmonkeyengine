package com.jme3.shadow;

import com.jme3.light.Light;
import com.jme3.shader.*;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.RuntimeArrayField;
import com.jme3.util.struct.Std430Struct;
import com.jme3.material.InstancedShader;

import static com.jme3.shader.struct.ShaderStructs.*;

/**
 * Shader library computing the shadows of an {@link AbstractShadowRenderer}: the shadow maps and
 * the data of the {@link ShadowPass shadow pass} being rendered, and the code computing the
 * shadows of every kind of light, picked by {@link #LIGHT_TYPE}.
 * <p>
 * A shader holds an instance of its own and calls its methods while generating its entry points,
 * which imports the library into the shader being compiled. Shaders whose nodes cast and receive
 * shadows declare entry points under the {@value #PRE_SHADOW} tag, rendering casters into a shadow
 * map, and the {@value #POST_SHADOW} tag, rendering receivers over the scene with how lit each
 * fragment is, which is multiplied into the scene's color. A post shadow entry point computes the
 * fragment's world position, discards it with {@link #discardBackFace} if it may face away from
 * the light, and outputs {@link #getShadowColor} of {@link #computeShadow}. The index of the pass
 * being rendered, which every method takes, is usually a push constant.
 * <p>
 * The library's descriptors occupy descriptor set {@value #SHADOW_SET}, which shaders using it must
 * leave free. Its specialization constants are numbered by the shader importing it, and can be
 * given other defaults by declaring constants created from them.
 */
@ShadingLangs(glsl = 460)
public class ShadowLibrary extends Shader {

    /**
     * Tag of the entry points rendering shadow casters into a shadow map. Casters only write depth,
     * so these are the {@link InstancedShader#DEPTH depth} entry points.
     */
    public static final String PRE_SHADOW = InstancedShader.DEPTH;
    /**
     * Tag of the entry points rendering shadows over shadow receivers.
     */
    public static final String POST_SHADOW = "postShadow";
    /**
     * Descriptor set of the shadow globals.
     */
    public static final int SHADOW_SET = 2;
    /**
     * Largest number of shadow maps a renderer may have.
     */
    public static final int MAX_SHADOW_MAPS = 6;

    // layout of a pass's data, in vec4 from the pass's first: see AbstractShadowRenderer.PassData
    static final int VEC_PARAMS = 0; // intensity, PCF edge, map size, 1 / map size
    static final int VEC_FADE = 1; // fade start, 1 / fade length
    static final int VEC_CAMERA_LOCATION = 2;
    static final int VEC_CAMERA_DIRECTION = 3;
    static final int VEC_SPLITS = 4;
    static final int VEC_LIGHT_POSITION = 5;
    static final int VEC_LIGHT_DIRECTION = 6;
    // matrices take four vectors each, one per column
    static final int MAT_INVERSE_VIEW_PROJECTION = 7;
    static final int MAT_LIGHT_VIEW_PROJECTION = 11;
    static final int PASS_VECTORS = MAT_LIGHT_VIEW_PROJECTION + 4 * MAX_SHADOW_MAPS;

    private static final String FUNCTIONS = "jme_shadowFunctions";

    /**
     * The data of every pass rendered this frame, {@value #PASS_VECTORS} vectors per pass.
     */
    public static class PassBlock extends Std430Struct {
        public final RuntimeArrayField<Vec4Field> vectors = add(new RuntimeArrayField<>(new Vec4Field()));
    }

    private final Storage<PassBlock> shadowPasses = Global.storage(SHADOW_SET, new PassBlock());

    // each shadow map is bound twice, to be sampled with or without hardware comparison
    private final Sampler<Sampler2DShadow> shadowMap0 = Global.sampler(SHADOW_SET, new Sampler2DShadow());
    private final Sampler<Sampler2DShadow> shadowMap1 = Global.sampler(SHADOW_SET, new Sampler2DShadow());
    private final Sampler<Sampler2DShadow> shadowMap2 = Global.sampler(SHADOW_SET, new Sampler2DShadow());
    private final Sampler<Sampler2DShadow> shadowMap3 = Global.sampler(SHADOW_SET, new Sampler2DShadow());
    private final Sampler<Sampler2DShadow> shadowMap4 = Global.sampler(SHADOW_SET, new Sampler2DShadow());
    private final Sampler<Sampler2DShadow> shadowMap5 = Global.sampler(SHADOW_SET, new Sampler2DShadow());
    private final Sampler<Sampler2D> depthMap0 = Global.sampler(SHADOW_SET, new Sampler2D());
    private final Sampler<Sampler2D> depthMap1 = Global.sampler(SHADOW_SET, new Sampler2D());
    private final Sampler<Sampler2D> depthMap2 = Global.sampler(SHADOW_SET, new Sampler2D());
    private final Sampler<Sampler2D> depthMap3 = Global.sampler(SHADOW_SET, new Sampler2D());
    private final Sampler<Sampler2D> depthMap4 = Global.sampler(SHADOW_SET, new Sampler2D());
    private final Sampler<Sampler2D> depthMap5 = Global.sampler(SHADOW_SET, new Sampler2D());

    /**
     * {@link Light.Type#getId() Id} of the type of the light casting the shadows: directional,
     * point or spot.
     */
    public final Specialization<Int> LIGHT_TYPE = Global.specialization(Int(Light.Type.Directional.getId()));
    public final Specialization<Bool> BACKFACE_SHADOWS = Global.specialization(True());
    public final Specialization<Bool> FADE = Global.specialization(False());
    public final Specialization<Bool> HARDWARE_SHADOWS = Global.specialization(True());
    /**
     * {@link EdgeFilteringMode#getMaterialParamValue() Value} of the edge filtering mode.
     */
    public final Specialization<Int> FILTER_MODE = Global.specialization(Int(EdgeFilteringMode.Bilinear.getMaterialParamValue()));

    // the shader the library was imported into
    private Shader host;

    /**
     * Imports this library into the shader being compiled, if not already imported into the stage
     * being generated. Called by every method generating code.
     */
    private void use() {
        ShaderLogic current = ShaderLogic.get();
        if (logic != current) {
            Shader source = current.getSource();
            if (host != null && host != source) {
                throw new IllegalStateException("A shadow library can only be used by one shader.");
            }
            compileAsLibrary(source);
            host = source;
        }
    }

    /**
     * Gets the shader this library was imported into, which its globals are registered with.
     *
     * @return the host shader, or null if no shader using it has been compiled
     */
    public Shader getHost() {
        return host;
    }

    /**
     * Computes a world position from a clip space position, e.g. of a vertex transformed by a
     * world view projection matrix, with the camera of the shadow pass being rendered.
     *
     * @param pass index of the shadow pass being rendered
     * @param clipPosition clip space position
     * @return expression of the world position
     */
    public Vec3 getWorldPosition(Int pass, Vec4 clipPosition) {
        if (calling()) {
            use();
            return call(this::getWorldPosition, pass, clipPosition);
        }
        Vec4 world = getShadowMatrix(pass, Int(MAT_INVERSE_VIEW_PROJECTION)).mult(clipPosition);
        return world.xyz().div(new Vec3(world.w()));
    }

    /**
     * @param pass index of the shadow pass being rendered
     * @return expression of the location of the camera the shadows are rendered for
     */
    public Vec3 getCameraLocation(Int pass) {
        if (calling()) {
            use();
            return call(this::getCameraLocation, pass);
        }
        return getShadowVector(pass, Int(VEC_CAMERA_LOCATION)).xyz();
    }

    /**
     * Tests whether a fragment faces away from the light, when back face shadows are off, since
     * such faces are already dark, and are not to be shadowed.
     *
     * @param pass index of the shadow pass being rendered
     * @param worldNormal normal of the fragment in world space, need not be normalized
     * @param worldPosition position of the fragment in world space
     * @return expression, true if the fragment is not to be shadowed
     */
    public Bool isBackFace(Int pass, Vec3 worldNormal, Vec3 worldPosition) {
        if (calling()) {
            use();
            return call(this::isBackFace, pass, worldNormal, worldPosition);
        }
        Bool back = new Bool(false);
        If(BACKFACE_SHADOWS.use().eq(False()), () -> {
            back.set(worldNormal.dot(getLightDirection(pass, worldPosition)).gt(0f));
        });
        return back;
    }

    /**
     * Discards the fragment if it {@link #isBackFace faces away from the light}, when back face
     * shadows are off. Fragment stages only.
     *
     * @param pass index of the shadow pass being rendered
     * @param worldNormal normal of the fragment in world space, need not be normalized
     * @param worldPosition position of the fragment in world space
     */
    public void discardBackFace(Int pass, Vec3 worldNormal, Vec3 worldPosition) {
        if (calling()) {
            use();
            call(this::discardBackFace, pass, worldNormal, worldPosition);
            return;
        }
        If(isBackFace(pass, worldNormal, worldPosition), this::Discard);
    }

    /**
     * Computes how lit a fragment is by the light, with the shadow intensity and fade applied.
     * Spot lights cast no shadows behind them.
     *
     * @param pass index of the shadow pass being rendered
     * @param worldPosition position of the fragment in world space
     * @return expression of the fraction of light reaching the fragment, from 1 - intensity in
     *         full shadow to 1 out of shadow
     */
    public Flt computeShadow(Int pass, Vec3 worldPosition) {
        if (calling()) {
            use();
            return call(this::computeShadow, pass, worldPosition);
        }
        Vec4 pos = new Vec4(worldPosition, 1f);
        Flt viewDepth = worldPosition.sub(getShadowVector(pass, Int(VEC_CAMERA_LOCATION)).xyz())
                .dot(getShadowVector(pass, Int(VEC_CAMERA_DIRECTION)).xyz());
        Flt shadow = new Flt(1f);
        If(LIGHT_TYPE.use().eq(Light.Type.Directional.getId()), () -> {
            computeDirectionalShadow(pass, shadow, pos, viewDepth);
        }).ElseIf(() -> LIGHT_TYPE.use().eq(Light.Type.Point.getId()), () -> {
            computePointShadow(pass, shadow, pos);
        }).Else(() -> {
            computeSpotShadow(pass, shadow, pos);
        });
        If(FADE.use(), () -> {
            Vec4 fade = getShadowVector(pass, Int(VEC_FADE));
            Flt t = math.max(Float(0f), viewDepth.sub(fade.x()).mult(fade.y()));
            shadow.set(math.max(Float(0f), math.mix(shadow, Float(1f), t)));
        });
        Flt intensity = getShadowVector(pass, Int(VEC_PARAMS)).x();
        shadow.set(shadow.mult(intensity).add(Float(1f).sub(intensity)));
        return shadow;
    }

    /**
     * @param shadow how lit the fragment is, as computed by {@link #computeShadow}
     * @return expression of the color a post shadow entry point outputs, which is multiplied into
     *         the scene's color
     */
    public Vec4 getShadowColor(Flt shadow) {
        if (calling()) {
            use();
            return call(this::getShadowColor, shadow);
        }
        return new Vec4(new Vec3(shadow), 1f);
    }

    /**
     * Picks the shadow map of the frustum split the fragment is in, sampling the farther splits,
     * which cover more of the scene per texel, with smaller filter offsets. Leaves
     * {@code shadow} as it is if the fragment is past the last split.
     */
    private void computeDirectionalShadow(Int pass, @In @Out Flt shadow, Vec4 pos, Flt viewDepth) {
        if (calling()) {
            call(this::computeDirectionalShadow, pass, shadow, pos, viewDepth);
            return;
        }
        Vec4 splits = getShadowVector(pass, Int(VEC_SPLITS));
        If(viewDepth.lt(splits.x()), () -> {
            shadow.set(getShadow(pass, getHardwareShadowMap(0).use(), getDepthMap(0).use(),
                    projectToShadowMap(pass, Int(0), pos), Float(1f)));
        }).ElseIf(() -> viewDepth.lt(splits.y()), () -> {
            shadow.set(getShadow(pass, getHardwareShadowMap(1).use(), getDepthMap(1).use(),
                    projectToShadowMap(pass, Int(1), pos), Float(0.5f)));
        }).ElseIf(() -> viewDepth.lt(splits.z()), () -> {
            shadow.set(getShadow(pass, getHardwareShadowMap(2).use(), getDepthMap(2).use(),
                    projectToShadowMap(pass, Int(2), pos), Float(0.25f)));
        }).ElseIf(() -> viewDepth.lt(splits.w()), () -> {
            shadow.set(getShadow(pass, getHardwareShadowMap(3).use(), getDepthMap(3).use(),
                    projectToShadowMap(pass, Int(3), pos), Float(0.125f)));
        });
    }

    /**
     * Picks the shadow map of the cube face the fragment is seen through from the light.
     */
    private void computePointShadow(Int pass, @In @Out Flt shadow, Vec4 pos) {
        if (calling()) {
            call(this::computePointShadow, pass, shadow, pos);
            return;
        }
        declareShadowFunctions();
        Int face = new Int(String.format("jme_pointShadowFace(%s-%s)",
                pos.xyz(), getShadowVector(pass, Int(VEC_LIGHT_POSITION)).xyz())).copy();
        IfChain chain = If(face.eq(0), () -> {
            shadow.set(getShadow(pass, getHardwareShadowMap(0).use(), getDepthMap(0).use(),
                    projectToShadowMap(pass, Int(0), pos), Float(1f)));
        });
        for (int i = 1; i < MAX_SHADOW_MAPS; i++) {
            int map = i;
            chain.ElseIf(() -> face.eq(map), () -> {
                shadow.set(getShadow(pass, getHardwareShadowMap(map).use(), getDepthMap(map).use(),
                        projectToShadowMap(pass, Int(map), pos), Float(1f)));
            });
        }
    }

    /**
     * Samples the shadow map, fading the shadow out toward the edge of the light's cone. Leaves
     * {@code shadow} as it is if the fragment is behind the light.
     */
    private void computeSpotShadow(Int pass, @In @Out Flt shadow, Vec4 pos) {
        if (calling()) {
            call(this::computeSpotShadow, pass, shadow, pos);
            return;
        }
        declareShadowFunctions();
        Vec3 fromLight = pos.xyz().sub(getShadowVector(pass, Int(VEC_LIGHT_POSITION)).xyz());
        If(fromLight.dot(getShadowVector(pass, Int(VEC_LIGHT_DIRECTION)).xyz()).gte(0f), () -> {
            Vec4 proj = projectToShadowMap(pass, Int(0), pos);
            shadow.set(new Flt(String.format("jme_spotShadowFalloff(%s,%s)",
                    getShadow(pass, getHardwareShadowMap(0).use(), getDepthMap(0).use(), proj, Float(1f)), proj)));
        });
    }

    /**
     * Gets the direction light travels in to reach a fragment. Only its side matters, so it is not
     * normalized.
     */
    private Vec3 getLightDirection(Int pass, Vec3 worldPosition) {
        if (calling()) return call(this::getLightDirection, pass, worldPosition);
        Vec3 dir = getShadowVector(pass, Int(VEC_LIGHT_DIRECTION)).xyz();
        If(LIGHT_TYPE.use().eq(Light.Type.Directional.getId()).eq(False()), () -> {
            dir.set(worldPosition.sub(getShadowVector(pass, Int(VEC_LIGHT_POSITION)).xyz()));
        });
        return dir;
    }

    /**
     * Projects a world position into shadow map {@code map}'s texture space.
     *
     * @return expression of the texture coordinate (xy) and depth (z) of {@code worldPosition}
     *         in the shadow map, with w = 1
     */
    private Vec4 projectToShadowMap(Int pass, Int map, Vec4 worldPosition) {
        if (calling()) return call(this::projectToShadowMap, pass, map, worldPosition);
        Int first = map.times(4).plus(MAT_LIGHT_VIEW_PROJECTION);
        Vec4 clip = getShadowMatrix(pass, first).mult(worldPosition);
        // shadow maps are rendered with the viewport flipped vertically, as every viewport is
        return new Vec4(String.format("vec4(%1$s.xyz/%1$s.w*vec3(0.5,-0.5,1.0)+vec3(0.5,0.5,0.0),1.0)", clip));
    }

    /**
     * Samples a shadow map with the renderer's {@link EdgeFilteringMode edge filtering} and
     * {@link CompareMode compare mode}.
     *
     * @param hardwareMap the shadow map, sampled comparing depth in hardware
     * @param depthMap the same shadow map, sampled reading its depth
     * @param borderScale scale of the filter's sampling offsets
     * @return expression of the fraction of light reaching the fragment, 1 outside the shadow map
     */
    private Flt getShadow(Int pass, Sampler2DShadow hardwareMap, Sampler2D depthMap, Vec4 projCoord, Flt borderScale) {
        if (calling()) return call(this::getShadow, pass, hardwareMap, depthMap, projCoord, borderScale);
        declareShadowFunctions();
        return new Flt(String.format("jme_getShadow(%s,%s,%s,%s,%s,%s,%s)", hardwareMap, depthMap, projCoord,
                getShadowVector(pass, Int(VEC_PARAMS)), borderScale, FILTER_MODE.use(), HARDWARE_SHADOWS.use()));
    }

    /**
     * @param pass index of the shadow pass being rendered
     * @param index index of the vector within the pass's data
     * @return expression of the vector
     */
    private Vec4 getShadowVector(Int pass, Int index) {
        if (calling()) return call(this::getShadowVector, pass, index);
        return var(index(shadowPasses.use().vectors, pass.times(PASS_VECTORS).add(index)));
    }

    /**
     * @param pass index of the shadow pass being rendered
     * @param firstVector index of the matrix's first column within the pass's data
     * @return expression of the matrix
     */
    private Mat4 getShadowMatrix(Int pass, Int firstVector) {
        if (calling()) return call(this::getShadowMatrix, pass, firstVector);
        return new Mat4(getShadowVector(pass, firstVector), getShadowVector(pass, firstVector.plus(1)),
                getShadowVector(pass, firstVector.plus(2)), getShadowVector(pass, firstVector.plus(3)));
    }

    /**
     * @param map shadow map index
     * @return sampler of shadow map {@code map} comparing depth in hardware
     */
    public Sampler<Sampler2DShadow> getHardwareShadowMap(int map) {
        switch (checkMap(map)) {
            case 0: return shadowMap0;
            case 1: return shadowMap1;
            case 2: return shadowMap2;
            case 3: return shadowMap3;
            case 4: return shadowMap4;
            default: return shadowMap5;
        }
    }

    /**
     * @param map shadow map index
     * @return sampler of shadow map {@code map} reading its depth
     */
    public Sampler<Sampler2D> getDepthMap(int map) {
        switch (checkMap(map)) {
            case 0: return depthMap0;
            case 1: return depthMap1;
            case 2: return depthMap2;
            case 3: return depthMap3;
            case 4: return depthMap4;
            default: return depthMap5;
        }
    }

    /**
     * @return the storage buffer of the shadow passes' data
     */
    public Storage<PassBlock> getShadowPasses() {
        return shadowPasses;
    }

    private static int checkMap(int map) {
        if (map < 0 || map >= MAX_SHADOW_MAPS) {
            throw new IndexOutOfBoundsException("Shadow map " + map + " out of range [0, " + MAX_SHADOW_MAPS + ").");
        }
        return map;
    }

    /**
     * Declares the functions sampling shadow maps in the stage being generated, once. They
     * reference no global, which they are passed as arguments instead, so they are placed before
     * whatever calls them whatever order the globals are placed in.
     */
    private void declareShadowFunctions() {
        if (logic.startBlock(FUNCTIONS)) {
            StringBuilder glsl = new StringBuilder();
            glsl.append("const vec2 jme_poissonDisk[12]=vec2[12](")
                    .append("vec2(-0.1711046,-0.425016),vec2(-0.7829809,0.2162201),vec2(-0.2380269,-0.8835521),")
                    .append("vec2(0.4198045,0.1687819),vec2(-0.684418,-0.3186957),vec2(0.6026866,-0.2587841),")
                    .append("vec2(-0.2412762,0.3913516),vec2(0.4720655,-0.7664126),vec2(0.9571564,0.2680693),")
                    .append("vec2(-0.5238616,0.802707),vec2(0.5653144,0.60262),vec2(0.0123658,0.8627419));");
            // 1 if the coordinate is outside the shadow map
            glsl.append("float jme_shadowBorder(vec2 c){vec4 t=vec4(c,0.0,1.0);t=step(t.wwxy,t.xyzz);return dot(t,t);}");
            appendFilterFunctions(glsl, Sampler2DShadow.TYPE, "texture(tex,c.xyz)");
            appendFilterFunctions(glsl, Sampler2D.TYPE, "step(c.z,texture(tex,c.xy).r)");
            glsl.append("float jme_getShadow(sampler2DShadow hw,sampler2D sw,vec4 c,vec4 params,float scale,int mode,bool hardware){")
                    .append("return hardware?jme_getShadow(hw,c,params,scale,mode,true):jme_getShadow(sw,c,params,scale,mode,false);}");
            // the point light shadow map facing along v: -y, +y, -z, +z, -x, +x
            glsl.append("int jme_pointShadowFace(vec3 v){vec3 a=abs(v);float m=max(a.x,max(a.y,a.z));")
                    .append("if(m==a.y)return v.y<0.0?0:1;if(m==a.z)return v.z<0.0?2:3;return v.x<0.0?4:5;}");
            // fades a spot light's shadow out toward the edge of its cone, 0.9 to 1 of its radius
            glsl.append("float jme_spotShadowFalloff(float shadow,vec4 c){")
                    .append("float f=(length(c.xy*2.0-1.0)-0.9)/0.1;return mix(shadow,1.0,clamp(f,0.0,1.0));}");
            logic.add(glsl.toString());
            logic.endBlock();
        }
    }

    /**
     * Appends the filtering functions for shadow maps of the sampler type {@code type}, which
     * GLSL overloads by that type. {@code params} is (intensity, PCF edge, map size, 1 / map size).
     *
     * @param compare expression comparing the depth {@code c.z} against shadow map {@code tex} at
     *                {@code c.xy}
     */
    private static void appendFilterFunctions(StringBuilder glsl, String type, String compare) {
        glsl.append("float jme_shadowCompare(").append(type).append(" tex,vec4 c){return ").append(compare).append(";}");
        glsl.append("float jme_shadowCompare(").append(type).append(" tex,vec4 c,vec2 offset,vec4 params,float scale){")
                .append("return jme_shadowCompare(tex,vec4(c.xy+offset*params.w*scale,c.zw));}");
        glsl.append("float jme_shadowNearest(").append(type).append(" tex,vec4 c){")
                .append("if(jme_shadowBorder(c.xy)>0.0)return 1.0;")
                .append("return jme_shadowCompare(tex,c);}");
        glsl.append("float jme_shadowBilinear(").append(type).append(" tex,vec4 c,vec4 params){")
                .append("if(jme_shadowBorder(c.xy)>0.0)return 1.0;")
                .append("vec4 g=vec4(jme_shadowCompare(tex,c,vec2(0.0,1.0),params,1.0),")
                .append("jme_shadowCompare(tex,c,vec2(1.0,1.0),params,1.0),")
                .append("jme_shadowCompare(tex,c,vec2(1.0,0.0),params,1.0),")
                .append("jme_shadowCompare(tex,c,vec2(0.0,0.0),params,1.0));")
                .append("vec2 f=fract(c.xy*params.z);vec2 mx=mix(g.wx,g.zy,f.x);return mix(mx.x,mx.y,f.y);}");
        glsl.append("float jme_shadowDither(").append(type).append(" tex,vec4 c,vec4 params,float scale){")
                .append("if(jme_shadowBorder(c.xy)>0.0)return 1.0;")
                .append("vec2 o=mod(floor(gl_FragCoord.xy),2.0);")
                .append("float s=jme_shadowCompare(tex,c,vec2(-1.5,1.5)+o,params,scale);")
                .append("s+=jme_shadowCompare(tex,c,vec2(0.5,1.5)+o,params,scale);")
                .append("s+=jme_shadowCompare(tex,c,vec2(-1.5,-0.5)+o,params,scale);")
                .append("s+=jme_shadowCompare(tex,c,vec2(0.5,-0.5)+o,params,scale);")
                .append("return s*0.25;}");
        glsl.append("float jme_shadowPcf(").append(type).append(" tex,vec4 c,vec4 params,float scale,float kernel){")
                .append("if(jme_shadowBorder(c.xy)>0.0)return 1.0;")
                .append("float bound=(kernel*0.5-0.5)*params.y;float s=0.0;")
                .append("for(float y=-bound;y<=bound;y+=params.y){")
                .append("for(float x=-bound;x<=bound;x+=params.y){")
                .append("s+=jme_shadowCompare(tex,c,vec2(x,y),params,scale);}}")
                .append("return s/(kernel*kernel);}");
        glsl.append("float jme_shadowPoisson(").append(type).append(" tex,vec4 c,vec4 params,float scale){")
                .append("if(jme_shadowBorder(c.xy)>0.0)return 1.0;")
                .append("vec2 texel=vec2(params.w*4.0*params.y*scale);float s=0.0;")
                .append("for(int i=0;i<12;i++){s+=jme_shadowCompare(tex,vec4(c.xy+jme_poissonDisk[i]*texel,c.zw));}")
                .append("return s*0.08333333333;}");
        // mode values are those of EdgeFilteringMode
        glsl.append("float jme_getShadow(").append(type).append(" tex,vec4 c,vec4 params,float scale,int mode,bool hardware){")
                .append("if(mode==1)return hardware?jme_shadowNearest(tex,c):jme_shadowBilinear(tex,c,params);")
                .append("if(mode==2)return jme_shadowDither(tex,c,params,scale);")
                .append("if(mode==3)return jme_shadowPcf(tex,c,params,scale,4.0);")
                .append("if(mode==4)return jme_shadowPoisson(tex,c,params,scale);")
                .append("if(mode==5)return jme_shadowPcf(tex,c,params,scale,8.0);")
                .append("return jme_shadowNearest(tex,c);}");
    }

}
