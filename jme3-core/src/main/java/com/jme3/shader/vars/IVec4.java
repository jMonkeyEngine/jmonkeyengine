package com.jme3.shader.vars;

public final class IVec4 extends MathVar<IVec4> {

    public static final String TYPE = "ivec4";

    public IVec4() {
        this("ivec4()");
        materialize();
    }

    public IVec4(int x, int y, int z, int w) {
        this(fmt("ivec4(%d,%d,%d,%d)", x, y, z, w));
        materialize();
    }

    public IVec4(Int x, Int y, Int z, Int w) {
        this(fmt("ivec4(%s,%s,%s,%s)", x, y, z, w));
        materialize();
    }

    public IVec4(IVec2 xy, int z, int w) {
        this(fmt("ivec4(%s,%d,%d)", xy, z, w));
        materialize();
    }

    public IVec4(IVec2 xy, Int z, Int w) {
        this(fmt("ivec4(%s,%s,%s)", xy, z, w));
        materialize();
    }

    public IVec4(IVec3 xyz, int w) {
        this(fmt("ivec4(%s,%d)", xyz, w));
        materialize();
    }

    public IVec4(IVec3 xyz, Int w) {
        this(fmt("ivec4(%s,%s)", xyz, w));
        materialize();
    }

    public IVec4(IVec4 xyzw) {
        this(fmt("ivec4(%s)", xyzw));
        materialize();
    }

    public IVec4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public IVec4 create(String exp) {
        return new IVec4(exp);
    }

    public Int x() {
        return new Int(fmt("%s.x", exp));
    }

    public Int y() {
        return new Int(fmt("%s.y", exp));
    }

    public Int z() {
        return new Int(fmt("%s.z", exp));
    }

    public Int w() {
        return new Int(fmt("%s.w", exp));
    }

    public Int r() {
        return new Int(fmt("%s.r", exp));
    }

    public Int g() {
        return new Int(fmt("%s.g", exp));
    }

    public Int b() {
        return new Int(fmt("%s.b", exp));
    }

    public Int a() {
        return new Int(fmt("%s.a", exp));
    }

    public IVec2 swizzle(char x, char y) {
        return new IVec2(fmt("%s.%c%c", exp, x, y));
    }

    public IVec3 swizzle(char x, char y, char z) {
        return new IVec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    public IVec4 swizzle(char x, char y, char z, char w) {
        return new IVec4(fmt("%s.%c%c%c%c", exp, x, y, z, w));
    }

    public Vec4 vec4() {
        return value(new Vec4(fmt("vec4(%s)", exp)));
    }

    public UVec4 uvec4() {
        return value(new UVec4(fmt("uvec4(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public IVec4 plus(Int s) {
        return value(new IVec4(fmt("(%s+%s)", exp, s)));
    }

    public IVec4 minus(Int s) {
        return value(new IVec4(fmt("(%s-%s)", exp, s)));
    }

    public IVec4 times(Int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    public IVec4 multiply(Int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    public IVec4 div(Int s) {
        return value(new IVec4(fmt("(%s/%s)", exp, s)));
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

    public IVec4 plus(int s) {
        return value(new IVec4(fmt("(%s+%s)", exp, s)));
    }

    public IVec4 minus(int s) {
        return value(new IVec4(fmt("(%s-%s)", exp, s)));
    }

    public IVec4 times(int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    public IVec4 multiply(int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    public IVec4 div(int s) {
        return value(new IVec4(fmt("(%s/%s)", exp, s)));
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

    public IVec4 rem(IVec4 d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public IVec4 mod(IVec4 d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public IVec4 remainder(IVec4 d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(IVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(IVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec4 rem(Int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public IVec4 mod(Int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public IVec4 remainder(Int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec4 rem(int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public IVec4 mod(int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public IVec4 remainder(int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec4 and(IVec4 v) {
        return value(new IVec4(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(IVec4 v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec4 or(IVec4 v) {
        return value(new IVec4(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(IVec4 v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec4 xor(IVec4 v) {
        return value(new IVec4(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(IVec4 v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec4 leftShift(IVec4 v) {
        return value(new IVec4(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(IVec4 v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec4 rightShift(IVec4 v) {
        return value(new IVec4(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(IVec4 v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec4 and(Int v) {
        return value(new IVec4(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(Int v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec4 or(Int v) {
        return value(new IVec4(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(Int v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec4 xor(Int v) {
        return value(new IVec4(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(Int v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec4 leftShift(Int v) {
        return value(new IVec4(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(Int v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec4 rightShift(Int v) {
        return value(new IVec4(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(Int v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec4 and(int v) {
        return value(new IVec4(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec4 or(int v) {
        return value(new IVec4(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec4 xor(int v) {
        return value(new IVec4(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec4 leftShift(int v) {
        return value(new IVec4(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec4 rightShift(int v) {
        return value(new IVec4(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec4 bitwiseNegate() {
        return value(new IVec4(fmt("(~%s)", exp)));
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
