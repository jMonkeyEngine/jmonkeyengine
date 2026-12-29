/*
 * Copyright (c) 2009-2026 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.environment.baker;

import com.jme3.shader.*;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.Std140Struct;
import com.jme3.shader.ShaderStage;

import static com.jme3.shader.struct.ShaderStructs.var;

/**
 * The kernels baking image based lighting, each drawn as a single triangle covering its target,
 * one entry point tag per kernel:
 * <ul>
 *     <li>{@value #SPECULAR}: one face of one mip level of the prefiltered specular cube map,
 *     importance sampling the GGX distribution of the {@link Constants#roughness roughness};</li>
 *     <li>{@value #IRRADIANCE}: one face of the diffuse irradiance cube map;</li>
 *     <li>{@value #BRDF}: the split sum BRDF lookup table, indexed by (N·V, roughness);</li>
 *     <li>{@value #SPHERICAL_HARMONICS}: the spherical harmonics coefficients, one per texel of
 *     a 9 by 1 target, with the sum of the weights in alpha;</li>
 *     <li>{@value #RESOLVE}: copies a texture rendered by a camera into a cube face, mirrored
 *     horizontally, since cube faces are seen from inside the cube.</li>
 * </ul>
 * The cube kernels sample the {@link #getEnvMap() environment map}. Face {@code f} of a cube
 * target is rendered with {@link Constants#face} set to {@code f}, faces being numbered +X, -X,
 * +Y, -Y, +Z, -Z.
 * <p>
 * Based on <a href="https://learnopengl.com/PBR/IBL/Diffuse-irradiance">Diffuse irradiance</a>
 * and <a href="https://learnopengl.com/PBR/IBL/Specular-IBL">Specular IBL</a>, by way of
 * Riccardo Balbo's original jME shaders.
 */
@ShadingLangs(glsl = 460)
public class IBLKernels extends Shader {

    /** Tag of the specular prefilter kernel. */
    public static final String SPECULAR = "specular";
    /** Tag of the irradiance kernel. */
    public static final String IRRADIANCE = "irradiance";
    /** Tag of the BRDF lookup table kernel. */
    public static final String BRDF = "brdf";
    /** Tag of the spherical harmonics kernel. */
    public static final String SPHERICAL_HARMONICS = "sphericalHarmonics";
    /** Tag of the cube face resolve kernel. */
    public static final String RESOLVE = "resolve";

    private static final String FUNCTIONS = "jme_iblFunctions";

    /**
     * Values pushed before each draw.
     */
    public static class Constants extends Std140Struct {
        /**
         * Cube face being rendered.
         */
        public final IntField face = add(new IntField());
        /**
         * Perceptual roughness of the specular mip level being rendered, from 0 to 1.
         */
        public final FloatField roughness = add(new FloatField());
        /**
         * 1 to compute spherical harmonics from {@link #sampleCount} Hammersley samples, 0 to
         * integrate every texel of the environment map.
         */
        public final IntField fastSphericalHarmonics = add(new IntField(1));
        /**
         * Number of Hammersley samples of the fast spherical harmonics.
         */
        public final IntField sampleCount = add(new IntField(8192));
        /**
         * If above 0, spherical harmonics are scaled by it, to fit a normalized target.
         */
        public final FloatField remapMaxValue = add(new FloatField());
    }

    private final PushConstants<Constants> constants = Global.pushConstants(new Constants());
    private final Sampler<SamplerCube> envMap = Global.sampler(0, new SamplerCube());
    private final Sampler<Sampler2D> source = Global.sampler(0, new Sampler2D());

    /**
     * Creates the kernels.
     *
     * @param name tag of the kernel to compile
     */
    public IBLKernels(String name) {
        super(name);
    }

    /**
     * Generates a triangle covering clip space from the vertex index, and passes on the texture
     * coordinate of the fragment within the target: (0, 0) at its first texel, (1, 1) past its
     * last, provided the viewport is not flipped.
     *
     * @param outTexCoord texture coordinate passed on
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = {SPECULAR, IRRADIANCE, BRDF, SPHERICAL_HARMONICS, RESOLVE})
    public void vertex(@Out(0) Vec2 outTexCoord) {
        Int i = gl.vertexIndex;
        // (0, 0), (2, 0), (0, 2): the half of the triangle past 1 is clipped away
        Vec2 texCoord = new Vec2(i.shiftLeft(1).mod(4).flt(), i.shiftRight(1).shiftLeft(1).flt());
        outTexCoord.set(texCoord);
        gl.clipPosition.set(texCoord.mult(new Vec2(2f, 2f)).sub(new Vec2(1f, 1f)).zw(0f, 1f));
    }

    /**
     * Prefilters one face of a specular mip level.
     *
     * @param texCoord texture coordinate
     * @param fragColor prefiltered color
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = SPECULAR)
    public void specular(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        declareFunctions();
        Constants c = getPushConstants().use();
        fragColor.set(new Vec4(String.format("vec4(jme_iblPrefilter(%s,jme_iblFaceDir(%s,%s),%s),1.0)",
                envMap.use(), var(c.face), texCoord, var(c.roughness))));
    }

    /**
     * Computes one face of the irradiance map.
     *
     * @param texCoord texture coordinate
     * @param fragColor irradiance
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = IRRADIANCE)
    public void irradiance(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        declareFunctions();
        fragColor.set(new Vec4(String.format("vec4(jme_iblIrradiance(%s,jme_iblFaceDir(%s,%s)),1.0)",
                envMap.use(), var(getPushConstants().use().face), texCoord)));
    }

    /**
     * Computes the BRDF lookup table.
     *
     * @param texCoord (N·V, roughness)
     * @param fragColor scale and bias in red and green
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = BRDF)
    public void brdf(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        declareFunctions();
        fragColor.set(new Vec4(String.format("vec4(jme_iblBrdf(%1$s.x,%1$s.y),0.0,0.0)", texCoord)));
    }

    /**
     * Computes one spherical harmonics coefficient per texel.
     *
     * @param texCoord texture coordinate
     * @param fragColor coefficient, with the sum of the weights in alpha
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = SPHERICAL_HARMONICS)
    public void sphericalHarmonics(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        declareFunctions();
        Constants c = getPushConstants().use();
        fragColor.set(new Vec4(String.format("jme_iblSh(%s,int(gl_FragCoord.x),%s!=0,%s,%s)",
                envMap.use(), var(c.fastSphericalHarmonics), var(c.sampleCount), var(c.remapMaxValue))));
    }

    /**
     * Copies a camera's render into a cube face, mirrored horizontally.
     *
     * @param texCoord texture coordinate
     * @param fragColor copied color
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = RESOLVE)
    public void resolve(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        fragColor.set(source.use().sample(new Vec2(String.format("vec2(1.0-%1$s.x,%1$s.y)", texCoord))));
    }

    /**
     * Declares the kernels' functions in the stage being generated, once. They reference no
     * global, which they are passed as arguments instead.
     */
    private void declareFunctions() {
        if (!logic.startBlock(FUNCTIONS)) {
            return;
        }
        StringBuilder g = new StringBuilder();
        g.append("const float JME_IBL_PI=3.14159265359;");
        g.append("float jme_iblRadicalInverse(uint bits){")
                .append("bits=(bits<<16u)|(bits>>16u);")
                .append("bits=((bits&0x55555555u)<<1u)|((bits&0xAAAAAAAAu)>>1u);")
                .append("bits=((bits&0x33333333u)<<2u)|((bits&0xCCCCCCCCu)>>2u);")
                .append("bits=((bits&0x0F0F0F0Fu)<<4u)|((bits&0xF0F0F0F0u)>>4u);")
                .append("bits=((bits&0x00FF00FFu)<<8u)|((bits&0xFF00FF00u)>>8u);")
                .append("return float(bits)*2.3283064365386963e-10;}");
        // (i / n, radical inverse of i, cos and sin of 2 pi i / n)
        g.append("vec4 jme_iblHammersley(uint i,uint n){float x=float(i)/float(n);float phi=2.0*JME_IBL_PI*x;")
                .append("return vec4(x,jme_iblRadicalInverse(i),cos(phi),sin(phi));}");
        // alpha is roughness squared, kept above a minimum so the distribution never degenerates
        g.append("float jme_iblSafeAlpha(float alpha){return max(alpha,0.0064);}");
        g.append("vec3 jme_iblSampleGGX(vec4 xi,float alpha,vec3 n){alpha=jme_iblSafeAlpha(alpha);float a2=alpha*alpha;")
                .append("float cosT=sqrt(clamp((1.0-xi.y)/(1.0+(a2-1.0)*xi.y),0.0,1.0));")
                .append("float sinT=sqrt(clamp(1.0-cosT*cosT,0.0,1.0));")
                .append("vec3 up=abs(n.z)<0.999?vec3(0.0,0.0,1.0):vec3(1.0,0.0,0.0);")
                .append("vec3 t=normalize(cross(up,n));vec3 b=cross(n,t);")
                .append("return normalize(t*(xi.z*sinT)+b*(xi.w*sinT)+n*cosT);}");
        g.append("float jme_iblSchlickGGX(float nv,float alpha){alpha=jme_iblSafeAlpha(alpha);float k=alpha/2.0;")
                .append("return nv/(nv*(1.0-k)+k);}");
        g.append("float jme_iblSmith(vec3 n,vec3 v,vec3 l,float alpha){")
                .append("return jme_iblSchlickGGX(max(dot(n,v),0.0),alpha)*jme_iblSchlickGGX(max(dot(n,l),0.0),alpha);}");
        // direction through texel coordinate c of cube face f, from NVTT
        g.append("vec3 jme_iblFaceDir(int f,vec2 c){vec2 uv=c*2.0-1.0;float u=uv.x;float v=uv.y;vec3 d;")
                .append("if(f==0)d=vec3(1.0,-v,-u);else if(f==1)d=vec3(-1.0,-v,u);")
                .append("else if(f==2)d=vec3(u,1.0,v);else if(f==3)d=vec3(u,-1.0,-v);")
                .append("else if(f==4)d=vec3(u,-v,1.0);else d=vec3(-u,-v,-1.0);")
                .append("return normalize(d);}");
        g.append("vec3 jme_iblPrefilter(samplerCube env,vec3 n,float roughness){")
                .append("float alpha=clamp(roughness,0.0,1.0);alpha*=alpha;const uint COUNT=1024u;")
                .append("vec3 sum=vec3(0.0);float weight=0.0;")
                .append("for(uint i=0u;i<COUNT;i++){vec3 h=jme_iblSampleGGX(jme_iblHammersley(i,COUNT),alpha,n);")
                .append("vec3 l=normalize(2.0*max(dot(n,h),0.0)*h-n);float nl=max(dot(n,l),0.0);")
                .append("if(nl>0.0){sum+=texture(env,l).rgb*nl;weight+=nl;}}")
                .append("return weight>0.001?sum/weight:sum;}");
        g.append("vec3 jme_iblIrradiance(samplerCube env,vec3 n){")
                .append("vec3 up=abs(n.y)<0.999?vec3(0.0,1.0,0.0):vec3(1.0,0.0,0.0);")
                .append("vec3 right=normalize(cross(up,n));up=cross(n,right);")
                .append("const float DELTA=0.025;vec3 sum=vec3(0.0);float count=0.0;")
                .append("for(float phi=0.0;phi<2.0*JME_IBL_PI;phi+=DELTA){")
                .append("for(float theta=0.0;theta<0.5*JME_IBL_PI;theta+=DELTA){")
                .append("vec3 t=vec3(sin(theta)*cos(phi),sin(theta)*sin(phi),cos(theta));")
                .append("sum+=texture(env,t.x*right+t.y*up+t.z*n).rgb*cos(theta)*sin(theta);count+=1.0;}}")
                .append("return JME_IBL_PI*sum/count;}");
        g.append("vec2 jme_iblBrdf(float nv,float roughness){nv=clamp(nv,0.0,1.0);")
                .append("float alpha=clamp(roughness,0.0,1.0);alpha*=alpha;")
                .append("vec3 v=vec3(sqrt(clamp(1.0-nv*nv,0.0,1.0)),0.0,nv);vec3 n=vec3(0.0,0.0,1.0);")
                .append("float a=0.0;float b=0.0;const uint COUNT=1024u;")
                .append("for(uint i=0u;i<COUNT;i++){vec3 h=jme_iblSampleGGX(jme_iblHammersley(i,COUNT),alpha,n);")
                .append("vec3 l=normalize(2.0*dot(v,h)*h-v);float nl=max(l.z,0.0);float nh=max(h.z,0.0);")
                .append("float vh=max(dot(v,h),0.0);")
                .append("if(nl>0.0){float gv=jme_iblSmith(n,v,l,alpha)*vh/max(nh*nv,1e-6);")
                .append("float fc=pow(1.0-clamp(vh,0.0,1.0),5.0);a+=(1.0-fc)*gv;b+=fc*gv;}}")
                .append("return vec2(a,b)/float(COUNT);}");
        // spherical harmonics, see SphericalHarmonics for the host version
        g.append("float jme_iblShBasis(vec3 d,int i){")
                .append("const float SQRT_PI=1.7724538509;const float SQRT_3_PI=0.9772050238;")
                .append("const float SQRT_5_PI=1.2615662610;const float SQRT_15_PI=2.1850968611;")
                .append("if(i==0)return 1.0/(2.0*SQRT_PI);if(i==1)return -SQRT_3_PI*d.y/2.0;")
                .append("if(i==2)return SQRT_3_PI*d.z/2.0;if(i==3)return -SQRT_3_PI*d.x/2.0;")
                .append("if(i==4)return SQRT_15_PI*d.x*d.y/2.0;if(i==5)return -SQRT_15_PI*d.y*d.z/2.0;")
                .append("if(i==6)return SQRT_5_PI*(-1.0+3.0*d.z*d.z)/4.0;if(i==7)return -SQRT_15_PI*d.x*d.z/2.0;")
                .append("return SQRT_15_PI*(d.x*d.x-d.y*d.y)/4.0;}");
        g.append("float jme_iblAreaElement(float x,float y){return atan(x*y,sqrt(x*x+y*y+1.0));}");
        g.append("float jme_iblTexelSolidAngle(float x,float y,float size,int f,out vec3 d){")
                .append("float u=2.0*(x+0.5)/size-1.0;float v=2.0*(y+0.5)/size-1.0;")
                .append("float a=size*size/pow(max(size-1.0,1.0),3.0);")
                .append("d=jme_iblFaceDir(f,vec2(a*u*u*u+u,a*v*v*v+v)*0.5+0.5);float inv=1.0/size;")
                .append("return jme_iblAreaElement(u-inv,v-inv)-jme_iblAreaElement(u-inv,v+inv)")
                .append("-jme_iblAreaElement(u+inv,v-inv)+jme_iblAreaElement(u+inv,v+inv);}");
        g.append("vec4 jme_iblSh(samplerCube env,int index,bool fast,int sampleCount,float remap){")
                .append("vec3 sh=vec3(0.0);float weight=0.0;")
                .append("if(fast){for(int s=0;s<sampleCount;s++){vec4 xi=jme_iblHammersley(uint(s),uint(sampleCount));")
                .append("float z=1.0-2.0*xi.x;float r=sqrt(max(0.0,1.0-z*z));float phi=2.0*JME_IBL_PI*xi.y;")
                .append("vec3 d=vec3(r*cos(phi),z,r*sin(phi));sh+=texture(env,d).rgb*jme_iblShBasis(d,index);weight+=1.0;}")
                .append("if(remap>0.0){float w=4.0*JME_IBL_PI/float(sampleCount);sh*=w;weight*=w;}}")
                .append("else{int n=textureSize(env,0).x;float size=float(n);")
                .append("for(int f=0;f<6;f++){for(int y=0;y<n;y++){for(int x=0;x<n;x++){vec3 d;")
                .append("float w=jme_iblTexelSolidAngle(float(x),float(y),size,f,d);")
                .append("sh+=texture(env,d).rgb*jme_iblShBasis(d,index)*w;weight+=w;}}}}")
                .append("if(remap>0.0){sh*=remap;weight*=remap;}")
                .append("return vec4(sh,weight);}");
        logic.add(g.toString());
        logic.endBlock();
    }

    /**
     * @return the push constants, which subclasses pushing more values may replace with push
     *         constants of their own subclass of {@link Constants}
     */
    @Override
    public PushConstants<? extends Constants> getPushConstants() {
        return constants;
    }

    /**
     * Returns the environment map sampler.
     *
     * @return the environment cube map the cube kernels sample
     */
    public Sampler<SamplerCube> getEnvMap() {
        return envMap;
    }

    /**
     * Returns the source texture sampler.
     *
     * @return the texture the {@value #RESOLVE} kernel copies
     */
    public Sampler<Sampler2D> getSource() {
        return source;
    }

}
