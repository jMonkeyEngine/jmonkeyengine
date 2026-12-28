package com.jme3.shader.vars;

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
        return value(new Vec4(fmt("texture(%s, %s)", exp, direction)));
    }

    public Vec4 sampleLod(Vec3 direction, Flt lod) {
        return value(new Vec4(fmt("textureLod(%s, %s, %s)", exp, direction, lod)));
    }

    /**
     * @param lod mip level
     * @return size of a face at {@code lod}
     */
    public IVec2 size(Int lod) {
        return value(new IVec2(fmt("textureSize(%s,%s)", exp, lod)));
    }

    public Int levels() {
        return value(new Int(fmt("textureQueryLevels(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Vec4 invoke(Vec3 direction) {
        return sample(direction);
    }

    public Vec4 call(Vec3 direction) {
        return sample(direction);
    }

}
