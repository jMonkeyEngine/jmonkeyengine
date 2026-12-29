package com.jme3.shader.vars;

/**
 * GLSL {@code sampler2D} var.
 */
public class Sampler2D extends AbstractVar<Sampler2D> {

    /** GLSL name of the type. */
    public static final String TYPE = "sampler2D";

    /**
     * Creates a var with an empty expression.
     */
    public Sampler2D() {
        this("");
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Sampler2D(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Sampler2D create(String exp) {
        return new Sampler2D(exp);
    }

    /**
     * Returns {@code texture(this, coord)}.
     *
     * @param coord texture coordinates
     * @return result
     */
    public Vec4 sample(Vec2 coord) {
        return value(new Vec4(fmt("texture(%s, %s)", exp, coord)));
    }

    /**
     * Returns {@code texture(this, coord, bias)}.
     *
     * @param coord texture coordinates
     * @param bias level of detail bias
     * @return result
     */
    public Vec4 sample(Vec2 coord, Flt bias) {
        return value(new Vec4(fmt("texture(%s, %s, %s)", exp, coord, bias)));
    }

    /**
     * Returns {@code textureLod(this, coord, lod)}.
     *
     * @param coord texture coordinates
     * @param lod level of detail
     * @return result
     */
    public Vec4 sampleLod(Vec2 coord, Flt lod) {
        return value(new Vec4(fmt("textureLod(%s, %s, %s)", exp, coord, lod)));
    }

    /**
     * Returns {@code textureGrad(this, coord, dx, dy)}.
     *
     * @param coord texture coordinates
     * @param dx operand
     * @param dy operand
     * @return result
     */
    public Vec4 sampleGrad(Vec2 coord, Flt dx, Flt dy) {
        return value(new Vec4(fmt("textureGrad(%s, %s, %s, %s)", exp, coord, dx, dy)));
    }

    /**
     * Returns {@code textureSize(this,lod)}.
     *
     * @param lod level of detail
     * @return result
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
     * @param coord texture coordinates
     * @return result
     */
    public Vec4 invoke(Vec2 coord) {
        return sample(coord);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sample}.
     *
     * @param coord texture coordinates
     * @return result
     */
    public Vec4 call(Vec2 coord) {
        return sample(coord);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sample}.
     *
     * @param coord texture coordinates
     * @param bias level of detail bias
     * @return result
     */
    public Vec4 invoke(Vec2 coord, Flt bias) {
        return sample(coord, bias);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sample}.
     *
     * @param coord texture coordinates
     * @param bias level of detail bias
     * @return result
     */
    public Vec4 call(Vec2 coord, Flt bias) {
        return sample(coord, bias);
    }

}
