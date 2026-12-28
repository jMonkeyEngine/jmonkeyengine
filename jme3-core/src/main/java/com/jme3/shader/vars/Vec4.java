package com.jme3.shader.vars;

public class Vec4 extends MathVar<Vec4> {

    public static final String TYPE = "vec4";

    /**
     * Constructs a zero vector.
     */
    public Vec4() {
        this("vec4(0.0)");
        materialize();
    }

    public Vec4(float x, float y, float z, float w) {
        this(fmt("vec4(%f,%f,%f,%f)", x, y, z, w));
        materialize();
    }

    public Vec4(Flt x, Flt y, Flt z, Flt w) {
        this(fmt("vec4(%s,%s,%s,%s)", x, y, z, w));
        materialize();
    }

    public Vec4(Vec2 xy, float z, float w) {
        this(fmt("vec4(%s,%f,%f)", xy, z, w));
        materialize();
    }

    public Vec4(Vec2 xy, Flt z, Flt w) {
        this(fmt("vec4(%s,%s,%s)", xy, z, w));
        materialize();
    }

    public Vec4(Vec3 xyz, float w) {
        this(fmt("vec4(%s,%f)", xyz, w));
        materialize();
    }

    public Vec4(Vec3 xyz, Flt w) {
        this(fmt("vec4(%s,%s)", xyz, w));
        materialize();
    }

    public Vec4(Vec4 xyzw) {
        this(fmt("vec4(%s)", xyzw));
        materialize();
    }

    public Vec4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Vec4 create(String exp) {
        return new Vec4(exp);
    }

    public Flt x() {
        return new Flt(fmt("%s.x", exp));
    }

    public Flt y() {
        return new Flt(fmt("%s.y", exp));
    }

    public Flt z() {
        return new Flt(fmt("%s.z", exp));
    }

    public Flt w() {
        return new Flt(fmt("%s.w", exp));
    }

    public Flt r() {
        return new Flt(fmt("%s.r", exp));
    }

    public Flt g() {
        return new Flt(fmt("%s.g", exp));
    }

    public Flt b() {
        return new Flt(fmt("%s.b", exp));
    }

    public Flt a() {
        return new Flt(fmt("%s.a", exp));
    }

    public Vec3 xyz() {
        return new Vec3(fmt("%s.xyz", exp));
    }

    public Vec3 rgb() {
        return new Vec3(fmt("%s.xyz", exp));
    }

    public Vec2 swizzle(char x, char y) {
        return new Vec2(fmt("%s.%c%c", exp, x, y));
    }

    public Vec3 swizzle(char x, char y, char z) {
        return new Vec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    public Vec4 swizzle(char x, char y, char z, char w) {
        return new Vec4(fmt("%s.%c%c%c%c", exp, x, y, z, w));
    }

    public IVec4 ivec4() {
        return value(new IVec4(fmt("ivec4(%s)", exp)));
    }

    public UVec4 uvec4() {
        return value(new UVec4(fmt("uvec4(%s)", exp)));
    }

    /**
     * @param s scalar
     * @return this vector with every component multiplied by {@code s}
     */
    public Vec4 mult(Flt s) {
        return value(new Vec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * @param s scalar
     * @return this vector with every component divided by {@code s}
     */
    public Vec4 div(Flt s) {
        return value(new Vec4(fmt("(%s/%s)", exp, s)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Vec4 plus(Flt s) {
        return value(new Vec4(fmt("(%s+%s)", exp, s)));
    }

    public Vec4 minus(Flt s) {
        return value(new Vec4(fmt("(%s-%s)", exp, s)));
    }

    public Vec4 times(Flt s) {
        return mult(s);
    }

    public Vec4 multiply(Flt s) {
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

    public Vec4 plus(float s) {
        return value(new Vec4(fmt("(%s+%s)", exp, s)));
    }

    public Vec4 minus(float s) {
        return value(new Vec4(fmt("(%s-%s)", exp, s)));
    }

    public Vec4 times(float s) {
        return value(new Vec4(fmt("(%s*%s)", exp, s)));
    }

    public Vec4 multiply(float s) {
        return value(new Vec4(fmt("(%s*%s)", exp, s)));
    }

    public Vec4 div(float s) {
        return value(new Vec4(fmt("(%s/%s)", exp, s)));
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

    public Vec4 rem(Vec4 d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec4 mod(Vec4 d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec4 remainder(Vec4 d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(Vec4 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(Vec4 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec4 rem(Flt d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec4 mod(Flt d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec4 remainder(Flt d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec4 rem(float d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec4 mod(float d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec4 remainder(float d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec4 power(Vec4 e) {
        return value(new Vec4(fmt("pow(%s,%s)", exp, e)));
    }

    public void powerAssign(Vec4 e) {
        emit("%s=pow(%s,%s);", exp, exp, e);
    }

    public Vec4 power(Flt e) {
        return value(new Vec4(fmt("pow(%s,%s)", exp, "vec4("+e+")")));
    }

    public void powerAssign(Flt e) {
        emit("%s=pow(%s,%s);", exp, exp, "vec4("+e+")");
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
