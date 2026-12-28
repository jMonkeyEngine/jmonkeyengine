package com.jme3.shader.vars;

public class Sampler2D extends AbstractVar<Sampler2D> {

    public static final String TYPE = "sampler2D";

    public Sampler2D() {
        this("");
    }

    public Sampler2D(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Sampler2D create(String exp) {
        return new Sampler2D(exp);
    }

    public Vec4 sample(Vec2 coord) {
        return value(new Vec4(fmt("texture(%s, %s)", exp, coord)));
    }

    public Vec4 sample(Vec2 coord, Flt bias) {
        return value(new Vec4(fmt("texture(%s, %s, %s)", exp, coord, bias)));
    }

    public Vec4 sampleLod(Vec2 coord, Flt lod) {
        return value(new Vec4(fmt("textureLod(%s, %s, %s)", exp, coord, lod)));
    }

    public Vec4 sampleGrad(Vec2 coord, Flt dx, Flt dy) {
        return value(new Vec4(fmt("textureGrad(%s, %s, %s, %s)", exp, coord, dx, dy)));
    }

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

    public Vec4 invoke(Vec2 coord) {
        return sample(coord);
    }

    public Vec4 call(Vec2 coord) {
        return sample(coord);
    }

    public Vec4 invoke(Vec2 coord, Flt bias) {
        return sample(coord, bias);
    }

    public Vec4 call(Vec2 coord, Flt bias) {
        return sample(coord, bias);
    }

}
