package com.jme3.shader.vars;

/**
 * A combined image sampler of a cube map, sampled by direction rather than by coordinate.
 */
public class SamplerCube extends AbstractVar<SamplerCube> {

    /** GLSL name of the type. */
    public static final String TYPE = "samplerCube";

    /**
     * Creates a var with an empty expression.
     */
    public SamplerCube() {
        this("");
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public SamplerCube(String exp) {
        super(TYPE, exp);
    }

    @Override
    public SamplerCube create(String exp) {
        return new SamplerCube(exp);
    }

    /**
     * Samples the cube map.
     *
     * @param direction direction to sample, which need not be normalized
     * @return the sampled color
     */
    public Vec4 sample(Vec3 direction) {
        return value(new Vec4(fmt("texture(%s, %s)", exp, direction)));
    }

    /**
     * Returns {@code textureLod(this, direction, lod)}.
     *
     * @param direction operand
     * @param lod level of detail
     * @return result
     */
    public Vec4 sampleLod(Vec3 direction, Flt lod) {
        return value(new Vec4(fmt("textureLod(%s, %s, %s)", exp, direction, lod)));
    }

    /**
     * Returns the size of a face.
     *
     * @param lod mip level
     * @return size of a face at {@code lod}
     */
    public IVec2 size(Int lod) {
        return value(new IVec2(fmt("textureSize(%s,%s)", exp, lod)));
    }

    /**
     * Returns {@code textureQueryLevels(this)}.
     *
     * @return result
     */
    public Int levels() {
        return value(new Int(fmt("textureQueryLevels(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Kotlin and Groovy operator; same as {@link #sample}.
     *
     * @param direction operand
     * @return result
     */
    public Vec4 invoke(Vec3 direction) {
        return sample(direction);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sample}.
     *
     * @param direction operand
     * @return result
     */
    public Vec4 call(Vec3 direction) {
        return sample(direction);
    }

}
