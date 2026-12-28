package com.jme3.shader.vars;

public final class UVec4 extends MathVar<UVec4> {

    public static final String TYPE = "uvec4";

    public UVec4() {
        this("uvec4()");
        materialize();
    }

    public UVec4(int x, int y, int z, int w) {
        this(fmt("uvec4(%d,%d,%d,%d)", x, y, z, w));
        materialize();
    }

    public UVec4(UInt x, UInt y, UInt z, UInt w) {
        this(fmt("uvec4(%s,%s,%s,%s)", x, y, z, w));
        materialize();
    }

    public UVec4(UVec2 xy, int z, int w) {
        this(fmt("uvec4(%s,%d,%d)", xy, z, w));
        materialize();
    }

    public UVec4(UVec2 xy, UInt z, UInt w) {
        this(fmt("uvec4(%s,%s,%s)", xy, z, w));
        materialize();
    }

    public UVec4(UVec3 xyz, int w) {
        this(fmt("uvec4(%s,%d)", xyz, w));
        materialize();
    }

    public UVec4(UVec3 xyz, UInt w) {
        this(fmt("uvec4(%s,%s)", xyz, w));
        materialize();
    }

    public UVec4(UVec4 xyzw) {
        this(fmt("uvec4(%s)", xyzw));
        materialize();
    }

    public UVec4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public UVec4 create(String exp) {
        return new UVec4(exp);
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

    public UInt w() {
        return new UInt(fmt("%s.w", exp));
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

    public UInt a() {
        return new UInt(fmt("%s.a", exp));
    }

    public UVec2 swizzle(char x, char y) {
        return new UVec2(fmt("%s.%c%c", exp, x, y));
    }

    public UVec3 swizzle(char x, char y, char z) {
        return new UVec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    public UVec4 swizzle(char x, char y, char z, char w) {
        return new UVec4(fmt("%s.%c%c%c%c", exp, x, y, z, w));
    }

    public Vec4 vec4() {
        return value(new Vec4(fmt("vec4(%s)", exp)));
    }

    public IVec4 ivec4() {
        return value(new IVec4(fmt("ivec4(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public UVec4 plus(UInt s) {
        return value(new UVec4(fmt("(%s+%s)", exp, s)));
    }

    public UVec4 minus(UInt s) {
        return value(new UVec4(fmt("(%s-%s)", exp, s)));
    }

    public UVec4 times(UInt s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    public UVec4 multiply(UInt s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    public UVec4 div(UInt s) {
        return value(new UVec4(fmt("(%s/%s)", exp, s)));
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

    public UVec4 plus(int s) {
        return value(new UVec4(fmt("(%s+%s)", exp, s)));
    }

    public UVec4 minus(int s) {
        return value(new UVec4(fmt("(%s-%s)", exp, s)));
    }

    public UVec4 times(int s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    public UVec4 multiply(int s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    public UVec4 div(int s) {
        return value(new UVec4(fmt("(%s/%s)", exp, s)));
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

    public UVec4 rem(UVec4 d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public UVec4 mod(UVec4 d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public UVec4 remainder(UVec4 d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(UVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(UVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec4 rem(UInt d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public UVec4 mod(UInt d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public UVec4 remainder(UInt d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec4 rem(int d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public UVec4 mod(int d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public UVec4 remainder(int d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public UVec4 and(UVec4 v) {
        return value(new UVec4(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(UVec4 v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec4 or(UVec4 v) {
        return value(new UVec4(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(UVec4 v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec4 xor(UVec4 v) {
        return value(new UVec4(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(UVec4 v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec4 leftShift(UVec4 v) {
        return value(new UVec4(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(UVec4 v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec4 rightShift(UVec4 v) {
        return value(new UVec4(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(UVec4 v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec4 and(UInt v) {
        return value(new UVec4(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(UInt v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec4 or(UInt v) {
        return value(new UVec4(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(UInt v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec4 xor(UInt v) {
        return value(new UVec4(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(UInt v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec4 leftShift(UInt v) {
        return value(new UVec4(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(UInt v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec4 rightShift(UInt v) {
        return value(new UVec4(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(UInt v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec4 and(int v) {
        return value(new UVec4(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    public UVec4 or(int v) {
        return value(new UVec4(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    public UVec4 xor(int v) {
        return value(new UVec4(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    public UVec4 leftShift(int v) {
        return value(new UVec4(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    public UVec4 rightShift(int v) {
        return value(new UVec4(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    public UVec4 bitwiseNegate() {
        return value(new UVec4(fmt("(~%s)", exp)));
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
