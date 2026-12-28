package com.jme3.shader.vars;

public final class IVec2 extends MathVar<IVec2> {

    public static final String TYPE = "ivec2";

    public IVec2() {
        this("ivec2()");
        materialize();
    }

    public IVec2(int x, int y) {
        this(fmt("ivec2(%d,%d)", x, y));
        materialize();
    }

    public IVec2(Int x, Int y) {
        this(fmt("ivec2(%s,%s)", x, y));
        materialize();
    }

    public IVec2(String exp) {
        super(TYPE, exp);
    }

    @Override
    public IVec2 create(String exp) {
        return new IVec2(exp);
    }

    public IVec2 x(int x) {
        emit("%s.x=%d;", exp, x);
        return this;
    }

    public IVec2 x(Int x) {
        emit("%s.x=%s;", exp, x);
        return this;
    }

    public IVec2 y(int y) {
        emit("%s.y=%d;", exp, y);
        return this;
    }

    public IVec2 y(Int y) {
        emit("%s.y=%s;", exp, y);
        return this;
    }

    public Int x() {
        return new Int(fmt("%s.x", exp));
    }

    public Int y() {
        return new Int(fmt("%s.y", exp));
    }

    public IVec2 xy() {
        return new IVec2(fmt("%s.xy", exp));
    }

    public IVec2 yx() {
        return new IVec2(fmt("%s.yx", exp));
    }

    public IVec3 z(int z) {
        return value(new IVec3(fmt("ivec3(%s,%d)", exp, z)));
    }

    public IVec3 z(Int z) {
        return value(new IVec3(fmt("ivec3(%s,%s)", exp, z)));
    }

    public IVec4 zw(int z, int w) {
        return value(new IVec4(fmt("ivec4(%s,%d,%d)", exp, z, w)));
    }

    public IVec4 zw(Int z, Int w) {
        return value(new IVec4(fmt("ivec4(%s,%s,%s)", exp, z, w)));
    }

    public Vec2 vec2() {
        return value(new Vec2(fmt("vec2(%s)", exp)));
    }

    public UVec2 uvec2() {
        return value(new UVec2(fmt("uvec2(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public IVec2 plus(Int s) {
        return value(new IVec2(fmt("(%s+%s)", exp, s)));
    }

    public IVec2 minus(Int s) {
        return value(new IVec2(fmt("(%s-%s)", exp, s)));
    }

    public IVec2 times(Int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    public IVec2 multiply(Int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    public IVec2 div(Int s) {
        return value(new IVec2(fmt("(%s/%s)", exp, s)));
    }

    public void plusAssign(Int s) {
        emit("%s+=%s;", exp, s);
    }

    public void minusAssign(Int s) {
        emit("%s-=%s;", exp, s);
    }

    public void timesAssign(Int s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(Int s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(Int s) {
        emit("%s/=%s;", exp, s);
    }

    public IVec2 plus(int s) {
        return value(new IVec2(fmt("(%s+%s)", exp, s)));
    }

    public IVec2 minus(int s) {
        return value(new IVec2(fmt("(%s-%s)", exp, s)));
    }

    public IVec2 times(int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    public IVec2 multiply(int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    public IVec2 div(int s) {
        return value(new IVec2(fmt("(%s/%s)", exp, s)));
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

    public IVec2 rem(IVec2 d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public IVec2 mod(IVec2 d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public IVec2 remainder(IVec2 d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(IVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(IVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec2 rem(Int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public IVec2 mod(Int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public IVec2 remainder(Int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec2 rem(int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public IVec2 mod(int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public IVec2 remainder(int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec2 and(IVec2 v) {
        return value(new IVec2(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(IVec2 v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec2 or(IVec2 v) {
        return value(new IVec2(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(IVec2 v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec2 xor(IVec2 v) {
        return value(new IVec2(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(IVec2 v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec2 leftShift(IVec2 v) {
        return value(new IVec2(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(IVec2 v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec2 rightShift(IVec2 v) {
        return value(new IVec2(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(IVec2 v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec2 and(Int v) {
        return value(new IVec2(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(Int v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec2 or(Int v) {
        return value(new IVec2(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(Int v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec2 xor(Int v) {
        return value(new IVec2(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(Int v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec2 leftShift(Int v) {
        return value(new IVec2(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(Int v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec2 rightShift(Int v) {
        return value(new IVec2(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(Int v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec2 and(int v) {
        return value(new IVec2(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec2 or(int v) {
        return value(new IVec2(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec2 xor(int v) {
        return value(new IVec2(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec2 leftShift(int v) {
        return value(new IVec2(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec2 rightShift(int v) {
        return value(new IVec2(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec2 bitwiseNegate() {
        return value(new IVec2(fmt("(~%s)", exp)));
    }

    public Int get(int i) {
        return new Int(fmt("%s[%s]", exp, i));
    }

    public Int getAt(int i) {
        return get(i);
    }

    public void set(int i, Int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(int i, Int c) {
        set(i, c);
    }

    public void set(int i, int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(int i, int c) {
        set(i, c);
    }

    public Int get(Int i) {
        return new Int(fmt("%s[%s]", exp, i));
    }

    public Int getAt(Int i) {
        return get(i);
    }

    public void set(Int i, Int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(Int i, Int c) {
        set(i, c);
    }

    public void set(Int i, int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    public void putAt(Int i, int c) {
        set(i, c);
    }

}
