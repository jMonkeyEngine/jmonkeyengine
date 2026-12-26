package com.jme3.vulkan.shadergen.vars;

/**
 * A combined image sampler of a cube map, sampled by direction rather than by coordinate.
 */
public class SamplerCube extends AbstractVar<SamplerCube> {

    public static final String TYPE = "samplerCube";

    public SamplerCube() {
        this("");
    }

    public SamplerCube(String exp) {
        super(TYPE, exp);
    }

    @Override
    public SamplerCube create(String exp) {
        return new SamplerCube(exp);
    }

    /**
     * @param direction direction to sample, which need not be normalized
     * @return the sampled color
     */
    public Vec4 sample(Vec3 direction) {
        return new Vec4(fmt("texture(%s, %s)", exp, direction));
    }

    public Vec4 sampleLod(Vec3 direction, Flt lod) {
        return new Vec4(fmt("textureLod(%s, %s, %s)", exp, direction, lod));
    }

    /**
     * @param lod mip level
     * @return size of a face at {@code lod}
     */
    public IVec2 size(Int lod) {
        return new IVec2(fmt("textureSize(%s,%s)", exp, lod));
    }

    public Int levels() {
        return new Int(fmt("textureQueryLevels(%s)", exp));
    }

}
