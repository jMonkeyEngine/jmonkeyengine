package com.jme3.shader.vars;

import com.jme3.image.SamplerInfo;

/**
 * A 2D depth texture sampled with depth comparison, whose sampler must have a
 * {@link SamplerInfo#setCompare compare operation}.
 */
public class Sampler2DShadow extends AbstractVar<Sampler2DShadow> {

    /** GLSL name of the type. */
    public static final String TYPE = "sampler2DShadow";

    /**
     * Creates a var with an empty expression.
     */
    public Sampler2DShadow() {
        this("");
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Sampler2DShadow(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Sampler2DShadow create(String exp) {
        return new Sampler2DShadow(exp);
    }

    /**
     * Compares {@code coord.z} against the depth at {@code coord.xy}, filtered as the sampler
     * filters.
     *
     * @param coord texture coordinate (xy) and reference depth (z)
     * @return fraction of the samples that pass the comparison
     */
    public Flt compare(Vec3 coord) {
        return value(new Flt(fmt("texture(%s, %s)", exp, coord)));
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

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Kotlin and Groovy operator; same as {@link #compare}.
     *
     * @param coord texture coordinates
     * @return result
     */
    public Flt invoke(Vec3 coord) {
        return compare(coord);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #compare}.
     *
     * @param coord texture coordinates
     * @return result
     */
    public Flt call(Vec3 coord) {
        return compare(coord);
    }

}
