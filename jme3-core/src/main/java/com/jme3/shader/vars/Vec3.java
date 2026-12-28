package com.jme3.shader.vars;

public class Vec3 extends MathVar<Vec3> {

    public static final String TYPE = "vec3";

    /**
     * Constructs a zero vector.
     */
    public Vec3() {
        this("vec3(0.0)");
        materialize();
    }

    public Vec3(float x, float y, float z) {
        this(fmt("vec3(%f,%f,%f)", x, y, z));
        materialize();
    }

    public Vec3(Flt x, Flt y, Flt z) {
        this(fmt("vec3(%s,%s,%s)", x, y, z));
        materialize();
    }

    public Vec3(Vec2 xy, float z) {
        this(fmt("vec3(%s,%f)", xy, z));
        materialize();
    }

    public Vec3(Vec2 xy, Flt z) {
        this(fmt("vec3(%s,%s)", xy, z));
        materialize();
    }

    public Vec3(Vec3 xyz) {
        this(fmt("vec3(%s)", xyz));
        materialize();
    }

    public Vec3(Flt xyz) {
        this(fmt("vec3(%s)", xyz));
        materialize();
    }

    public Vec3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Vec3 create(String exp) {
        return new Vec3(exp);
    }

    public Flt dot(Vec3 v) {
        return value(new Flt(fmt("dot(%s,%s)", exp, v)));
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

    public Flt r() {
        return new Flt(fmt("%s.r", exp));
    }

    public Flt g() {
        return new Flt(fmt("%s.g", exp));
    }

    public Flt b() {
        return new Flt(fmt("%s.b", exp));
    }

    public Vec3 xyz() {
        return new Vec3(fmt("%s.xyz", exp));
    }

    public Vec2 swizzle(char x, char y) {
        return new Vec2(fmt("%s.%c%c", exp, x, y));
    }

    public Vec3 swizzle(char x, char y, char z) {
        return new Vec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    public IVec3 ivec3() {
        return value(new IVec3(fmt("ivec3(%s)", exp)));
    }

    public UVec3 uvec3() {
        return value(new UVec3(fmt("uvec3(%s)", exp)));
    }

    public Vec3 mix(Vec3 v, Flt factor) {
        return value(new Vec3(fmt("mix(%s,%s,%s)", exp, v, factor)));
    }

    public Vec3 normalize() {
        return value(new Vec3(fmt("normalize(%s)", exp)));
    }

    /**
     * @param s scalar
     * @return this vector with every component multiplied by {@code s}
     */
    public Vec3 mult(Flt s) {
        return value(new Vec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * @param s scalar
     * @return this vector with every component divided by {@code s}
     */
    public Vec3 div(Flt s) {
        return value(new Vec3(fmt("(%s/%s)", exp, s)));
    }

    /**
     * @return this vector pointing the opposite way
     */
    public Vec3 negate() {
        return value(new Vec3(fmt("(-%s)", exp)));
    }

    public Vec3 unaryMinus() {
        return value(new Vec3(fmt("(-%s)", exp)));
    }

    public Vec3 cross(Vec3 v) {
        return value(new Vec3(fmt("cross(%s,%s)", exp, v)));
    }

    public Flt length() {
        return value(new Flt(fmt("length(%s)", exp)));
    }

    /**
     * Fragment stages only.
     *
     * @return rate of change of this vector across the screen's x axis
     */
    public Vec3 dFdx() {
        return value(new Vec3(fmt("dFdx(%s)", exp)));
    }

    /**
     * Fragment stages only.
     *
     * @return rate of change of this vector across the screen's y axis
     */
    public Vec3 dFdy() {
        return value(new Vec3(fmt("dFdy(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Vec3 plus(Flt s) {
        return value(new Vec3(fmt("(%s+%s)", exp, s)));
    }

    public Vec3 minus(Flt s) {
        return value(new Vec3(fmt("(%s-%s)", exp, s)));
    }

    public Vec3 times(Flt s) {
        return mult(s);
    }

    public Vec3 multiply(Flt s) {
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

    public Vec3 plus(float s) {
        return value(new Vec3(fmt("(%s+%s)", exp, s)));
    }

    public Vec3 minus(float s) {
        return value(new Vec3(fmt("(%s-%s)", exp, s)));
    }

    public Vec3 times(float s) {
        return value(new Vec3(fmt("(%s*%s)", exp, s)));
    }

    public Vec3 multiply(float s) {
        return value(new Vec3(fmt("(%s*%s)", exp, s)));
    }

    public Vec3 div(float s) {
        return value(new Vec3(fmt("(%s/%s)", exp, s)));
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

    public Vec3 rem(Vec3 d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec3 mod(Vec3 d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec3 remainder(Vec3 d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(Vec3 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(Vec3 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec3 rem(Flt d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec3 mod(Flt d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec3 remainder(Flt d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec3 rem(float d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec3 mod(float d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public Vec3 remainder(float d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    public void remAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public void remainderAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    public Vec3 power(Vec3 e) {
        return value(new Vec3(fmt("pow(%s,%s)", exp, e)));
    }

    public void powerAssign(Vec3 e) {
        emit("%s=pow(%s,%s);", exp, exp, e);
    }

    public Vec3 power(Flt e) {
        return value(new Vec3(fmt("pow(%s,%s)", exp, "vec3("+e+")")));
    }

    public void powerAssign(Flt e) {
        emit("%s=pow(%s,%s);", exp, exp, "vec3("+e+")");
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
