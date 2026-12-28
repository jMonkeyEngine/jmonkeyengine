package com.jme3.shader.vars;

public final class Vec2 extends MathVar<Vec2> {

    public static final String TYPE = "vec2";

    /**
     * Constructs a zero vector.
     */
    public Vec2() {
         this("vec2(0.0)");
        materialize();
    }

    public Vec2(float x, float y) {
        this(fmt("vec2(%f,%f)", x, y));
        materialize();
    }

    public Vec2(Flt x, Flt y) {
        this(fmt("vec2(%s,%s)", x, y));
        materialize();
    }

    public Vec2(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Vec2 create(String exp) {
        return new Vec2(exp);
    }

    public Vec2 x(float x) {
        emit("%s.x=%f;", exp, x);
        return this;
    }

    public Vec2 x(Flt x) {
        emit("%s.x=%s;", exp, x);
        return this;
    }

    public Vec2 y(float y) {
        emit("%s.y=%f;", exp, y);
        return this;
    }

    public Vec2 y(Flt y) {
        emit("%s.y=%s;", exp, y);
        return this;
    }

    public Flt x() {
        return new Flt(fmt("%s.x", exp));
    }

    public Flt y() {
        return new Flt(fmt("%s.y", exp));
    }

    public Vec2 xy() {
        return new Vec2(fmt("%s.xy", exp));
    }

    public Vec2 yx() {
        return new Vec2(fmt("%s.yx", exp));
    }

    public Vec3 z(float z) {
        return value(new Vec3(fmt("vec3(%s, %f)", exp, z)));
    }

    public Vec3 z(Flt z) {
        return value(new Vec3(fmt("vec3(%s, %s)", exp, z)));
    }

    public Vec4 zw(float z, float w) {
        return value(new Vec4(fmt("vec4(%s, %f, %f)", exp, z, w)));
    }

    public Vec4 zw(Flt z, Flt w) {
        return value(new Vec4(fmt("vec4(%s, %s, %s)", exp, z, w)));
    }

    public IVec2 ivec2() {
        return value(new IVec2(fmt("ivec2(%s)", exp)));
    }

    public UVec2 uvec2() {
        return value(new UVec2(fmt("uvec2(%s)", exp)));
    }

    /**
     * @param s scalar
     * @return this vector with every component multiplied by {@code s}
     */
    public Vec2 mult(Flt s) {
        return value(new Vec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * @param s scalar
     * @return this vector with every component divided by {@code s}
     */
    public Vec2 div(Flt s) {
        return value(new Vec2(fmt("(%s/%s)", exp, s)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Vec2 plus(Flt s) {
        return value(new Vec2(fmt("(%s+%s)", exp, s)));
    }

    public Vec2 minus(Flt s) {
        return value(new Vec2(fmt("(%s-%s)", exp, s)));
    }

    public Vec2 times(Flt s) {
        return mult(s);
    }

    public Vec2 multiply(Flt s) {
        return mult(s);
    }

    public void plusAssign(Flt s) {
        emit("%s+=%s;", exp, s);
    }

    public void minusAssign(Flt s) {
        emit("%s-=%s;", exp, s);
    }

    public void timesAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(Flt s) {
        emit("%s/=%s;", exp, s);
    }

    public Vec2 plus(float s) {
        return value(new Vec2(fmt("(%s+%s)", exp, s)));
    }

    public Vec2 minus(float s) {
        return value(new Vec2(fmt("(%s-%s)", exp, s)));
    }

    public Vec2 times(float s) {
        return value(new Vec2(fmt("(%s*%s)", exp, s)));
    }

    public Vec2 multiply(float s) {
        return value(new Vec2(fmt("(%s*%s)", exp, s)));
    }

    public Vec2 div(float s) {
        return value(new Vec2(fmt("(%s/%s)", exp, s)));
    }

    public void plusAssign(float s) {
        emit("%s+=%s;", exp, s);
    }

    public void minusAssign(float s) {
        emit("%s-=%s;", exp, s);
    }

    public void timesAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(float s) {
        emit("%s/=%s;", exp, s);
    }

    public Vec2 rem(Vec2 d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec2 mod(Vec2 d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec2 remainder(Vec2 d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(Vec2 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(Vec2 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec2 rem(Flt d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec2 mod(Flt d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec2 remainder(Flt d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec2 rem(float d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec2 mod(float d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec2 remainder(float d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec2 power(Vec2 e) {
        return value(new Vec2(fmt("pow(%s,%s)", exp, e)));
    }

    public void powerAssign(Vec2 e) {
        emit("%s=pow(%s,%s);", exp, exp, e);
    }

    public Vec2 power(Flt e) {
        return value(new Vec2(fmt("pow(%s,%s)", exp, "vec2("+e+")")));
    }

    public void powerAssign(Flt e) {
        emit("%s=pow(%s,%s);", exp, exp, "vec2("+e+")");
    }

    public Flt get(int i) {
        return new Flt(fmt("%s[%s]", exp, i));
    }

    public Flt getAt(int i) {
        return get(i);
    }

    public void set(int i, Flt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(int i, Flt c) {
        set(i, c);
    }

    public void set(int i, float c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(int i, float c) {
        set(i, c);
    }

    public Flt get(Int i) {
        return new Flt(fmt("%s[%s]", exp, i));
    }

    public Flt getAt(Int i) {
        return get(i);
    }

    public void set(Int i, Flt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(Int i, Flt c) {
        set(i, c);
    }

    public void set(Int i, float c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(Int i, float c) {
        set(i, c);
    }

}
