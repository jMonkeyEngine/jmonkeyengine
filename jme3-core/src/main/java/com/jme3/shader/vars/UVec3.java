package com.jme3.shader.vars;

public class UVec3 extends MathVar<UVec3> {

    public static final String TYPE = "uvec3";

    public UVec3() {
        this("uvec3()");
        materialize();
    }

    public UVec3(int x, int y, int z) {
        this(fmt("uvec3(%d,%d,%d)", x, y, z));
        materialize();
    }

    public UVec3(UInt x, UInt y, UInt z) {
        this(fmt("uvec3(%s,%s,%s)", x, y, z));
        materialize();
    }

    public UVec3(UVec2 xy, int z) {
        this(fmt("uvec3(%s,%d)", xy, z));
        materialize();
    }

    public UVec3(UVec2 xy, UInt z) {
        this(fmt("uvec3(%s,%s)", xy, z));
        materialize();
    }

    public UVec3(UVec3 xyz) {
        this(fmt("uvec3(%s)", xyz));
        materialize();
    }

    public UVec3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public UVec3 create(String exp) {
        return new UVec3(exp);
    }

    public UInt x() {
        return new UInt(fmt("%s.x", exp));
    }

    public UInt y() {
        return new UInt(fmt("%s.y", exp));
    }

    public UInt z() {
        return new UInt(fmt("%s.z", exp));
    }

    public UInt r() {
        return new UInt(fmt("%s.r", exp));
    }

    public UInt g() {
        return new UInt(fmt("%s.g", exp));
    }

    public UInt b() {
        return new UInt(fmt("%s.b", exp));
    }

    public UVec2 swizzle(char x, char y) {
        return new UVec2(fmt("%s.%c%c", exp, x, y));
    }

    public UVec3 swizzle(char x, char y, char z) {
        return new UVec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    public Vec3 vec3() {
        return value(new Vec3(fmt("vec3(%s)", exp)));
    }

    public IVec3 ivec3() {
        return value(new IVec3(fmt("ivec3(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public UVec3 plus(UInt s) {
        return value(new UVec3(fmt("(%s+%s)", exp, s)));
    }

    public UVec3 minus(UInt s) {
        return value(new UVec3(fmt("(%s-%s)", exp, s)));
    }

    public UVec3 times(UInt s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    public UVec3 multiply(UInt s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    public UVec3 div(UInt s) {
        return value(new UVec3(fmt("(%s/%s)", exp, s)));
    }

    public void plusAssign(UInt s) {
        emit("%s+=%s;", exp, s);
    }

    public void minusAssign(UInt s) {
        emit("%s-=%s;", exp, s);
    }

    public void timesAssign(UInt s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(UInt s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(UInt s) {
        emit("%s/=%s;", exp, s);
    }

    public UVec3 plus(int s) {
        return value(new UVec3(fmt("(%s+%s)", exp, s)));
    }

    public UVec3 minus(int s) {
        return value(new UVec3(fmt("(%s-%s)", exp, s)));
    }

    public UVec3 times(int s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    public UVec3 multiply(int s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    public UVec3 div(int s) {
        return value(new UVec3(fmt("(%s/%s)", exp, s)));
    }

    public void plusAssign(int s) {
        emit("%s+=%s;", exp, s);
    }

    public void minusAssign(int s) {
        emit("%s-=%s;", exp, s);
    }

    public void timesAssign(int s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(int s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(int s) {
        emit("%s/=%s;", exp, s);
    }

    public UVec3 rem(UVec3 d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public UVec3 mod(UVec3 d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public UVec3 remainder(UVec3 d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(UVec3 d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(UVec3 d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec3 rem(UInt d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public UVec3 mod(UInt d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public UVec3 remainder(UInt d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec3 rem(int d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public UVec3 mod(int d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public UVec3 remainder(int d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec3 and(UVec3 v) {
        return value(new UVec3(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(UVec3 v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec3 or(UVec3 v) {
        return value(new UVec3(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(UVec3 v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec3 xor(UVec3 v) {
        return value(new UVec3(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(UVec3 v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec3 leftShift(UVec3 v) {
        return value(new UVec3(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(UVec3 v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec3 rightShift(UVec3 v) {
        return value(new UVec3(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(UVec3 v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec3 and(UInt v) {
        return value(new UVec3(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(UInt v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec3 or(UInt v) {
        return value(new UVec3(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(UInt v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec3 xor(UInt v) {
        return value(new UVec3(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(UInt v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec3 leftShift(UInt v) {
        return value(new UVec3(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(UInt v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec3 rightShift(UInt v) {
        return value(new UVec3(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(UInt v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec3 and(int v) {
        return value(new UVec3(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec3 or(int v) {
        return value(new UVec3(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec3 xor(int v) {
        return value(new UVec3(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec3 leftShift(int v) {
        return value(new UVec3(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec3 rightShift(int v) {
        return value(new UVec3(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec3 bitwiseNegate() {
        return value(new UVec3(fmt("(~%s)", exp)));
    }

    public UInt get(int i) {
        return new UInt(fmt("%s[%s]", exp, i));
    }

    public UInt getAt(int i) {
        return get(i);
    }

    public void set(int i, UInt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(int i, UInt c) {
        set(i, c);
    }

    public void set(int i, int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(int i, int c) {
        set(i, c);
    }

    public UInt get(Int i) {
        return new UInt(fmt("%s[%s]", exp, i));
    }

    public UInt getAt(Int i) {
        return get(i);
    }

    public void set(Int i, UInt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(Int i, UInt c) {
        set(i, c);
    }

    public void set(Int i, int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(Int i, int c) {
        set(i, c);
    }

}
