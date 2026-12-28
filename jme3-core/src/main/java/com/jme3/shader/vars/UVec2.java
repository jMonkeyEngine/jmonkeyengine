package com.jme3.shader.vars;

public final class UVec2 extends MathVar<UVec2> {

    public static final String TYPE = "uvec2";

    public UVec2() {
        this("uvec2()");
        materialize();
    }

    public UVec2(int x, int y) {
        this(fmt("uvec2(%d,%d)", x, y));
        materialize();
    }

    public UVec2(UInt x, UInt y) {
        this(fmt("uvec2(%s,%s)", x, y));
        materialize();
    }

    public UVec2(String exp) {
        super(TYPE, exp);
    }

    @Override
    public UVec2 create(String exp) {
        return new UVec2(exp);
    }

    public UVec2 x(int x) {
        emit("%s.x=%d;", exp, x);
        return this;
    }

    public UVec2 x(UInt x) {
        emit("%s.x=%s;", exp, x);
        return this;
    }

    public UVec2 y(int y) {
        emit("%s.y=%d;", exp, y);
        return this;
    }

    public UVec2 y(UInt y) {
        emit("%s.y=%s;", exp, y);
        return this;
    }

    public UInt x() {
        return new UInt(fmt("%s.x", exp));
    }

    public UInt y() {
        return new UInt(fmt("%s.y", exp));
    }

    public UVec2 xy() {
        return new UVec2(fmt("%s.xy", exp));
    }

    public UVec2 yx() {
        return new UVec2(fmt("%s.yx", exp));
    }

    public UVec3 z(int z) {
        return value(new UVec3(fmt("uvec3(%s,%d)", exp, z)));
    }

    public UVec3 z(UInt z) {
        return value(new UVec3(fmt("uvec3(%s,%s)", exp, z)));
    }

    public UVec4 zw(int z, int w) {
        return value(new UVec4(fmt("uvec4(%s,%d,%d)", exp, z, w)));
    }

    public UVec4 zw(UInt z, UInt w) {
        return value(new UVec4(fmt("uvec4(%s,%s,%s)", exp, z, w)));
    }

    public Vec2 vec2() {
        return value(new Vec2(fmt("vec2(%s)", exp)));
    }

    public IVec2 ivec2() {
        return value(new IVec2(fmt("ivec2(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public UVec2 plus(UInt s) {
        return value(new UVec2(fmt("(%s+%s)", exp, s)));
    }

    public UVec2 minus(UInt s) {
        return value(new UVec2(fmt("(%s-%s)", exp, s)));
    }

    public UVec2 times(UInt s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    public UVec2 multiply(UInt s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    public UVec2 div(UInt s) {
        return value(new UVec2(fmt("(%s/%s)", exp, s)));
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

    public UVec2 plus(int s) {
        return value(new UVec2(fmt("(%s+%s)", exp, s)));
    }

    public UVec2 minus(int s) {
        return value(new UVec2(fmt("(%s-%s)", exp, s)));
    }

    public UVec2 times(int s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    public UVec2 multiply(int s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    public UVec2 div(int s) {
        return value(new UVec2(fmt("(%s/%s)", exp, s)));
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

    public UVec2 rem(UVec2 d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public UVec2 mod(UVec2 d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public UVec2 remainder(UVec2 d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(UVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(UVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec2 rem(UInt d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public UVec2 mod(UInt d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public UVec2 remainder(UInt d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec2 rem(int d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public UVec2 mod(int d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public UVec2 remainder(int d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec2 and(UVec2 v) {
        return value(new UVec2(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(UVec2 v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec2 or(UVec2 v) {
        return value(new UVec2(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(UVec2 v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec2 xor(UVec2 v) {
        return value(new UVec2(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(UVec2 v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec2 leftShift(UVec2 v) {
        return value(new UVec2(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(UVec2 v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec2 rightShift(UVec2 v) {
        return value(new UVec2(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(UVec2 v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec2 and(UInt v) {
        return value(new UVec2(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(UInt v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec2 or(UInt v) {
        return value(new UVec2(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(UInt v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec2 xor(UInt v) {
        return value(new UVec2(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(UInt v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec2 leftShift(UInt v) {
        return value(new UVec2(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(UInt v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec2 rightShift(UInt v) {
        return value(new UVec2(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(UInt v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec2 and(int v) {
        return value(new UVec2(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec2 or(int v) {
        return value(new UVec2(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec2 xor(int v) {
        return value(new UVec2(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec2 leftShift(int v) {
        return value(new UVec2(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec2 rightShift(int v) {
        return value(new UVec2(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec2 bitwiseNegate() {
        return value(new UVec2(fmt("(~%s)", exp)));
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
