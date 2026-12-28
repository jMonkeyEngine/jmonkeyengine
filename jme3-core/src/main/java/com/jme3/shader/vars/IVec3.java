package com.jme3.shader.vars;

public class IVec3 extends MathVar<IVec3> {

    public static final String TYPE = "ivec3";

    public IVec3() {
        this("ivec3()");
        materialize();
    }

    public IVec3(int x, int y, int z) {
        this(fmt("ivec3(%d,%d,%d)", x, y, z));
        materialize();
    }

    public IVec3(Int x, Int y, Int z) {
        this(fmt("ivec3(%s,%s,%s)", x, y, z));
        materialize();
    }

    public IVec3(IVec2 xy, int z) {
        this(fmt("ivec3(%s,%d)", xy, z));
        materialize();
    }

    public IVec3(IVec2 xy, Int z) {
        this(fmt("ivec3(%s,%s)", xy, z));
        materialize();
    }

    public IVec3(IVec3 xyz) {
        this(fmt("ivec3(%s)", xyz));
        materialize();
    }

    public IVec3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public IVec3 create(String exp) {
        return new IVec3(exp);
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

    public Int r() {
        return new Int(fmt("%s.r", exp));
    }

    public Int g() {
        return new Int(fmt("%s.g", exp));
    }

    public Int b() {
        return new Int(fmt("%s.b", exp));
    }

    public IVec2 swizzle(char x, char y) {
        return new IVec2(fmt("%s.%c%c", exp, x, y));
    }

    public IVec3 swizzle(char x, char y, char z) {
        return new IVec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    public Vec3 vec3() {
        return value(new Vec3(fmt("vec3(%s)", exp)));
    }

    public UVec3 uvec3() {
        return value(new UVec3(fmt("uvec3(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public IVec3 plus(Int s) {
        return value(new IVec3(fmt("(%s+%s)", exp, s)));
    }

    public IVec3 minus(Int s) {
        return value(new IVec3(fmt("(%s-%s)", exp, s)));
    }

    public IVec3 times(Int s) {
        return value(new IVec3(fmt("(%s*%s)", exp, s)));
    }

    public IVec3 multiply(Int s) {
        return value(new IVec3(fmt("(%s*%s)", exp, s)));
    }

    public IVec3 div(Int s) {
        return value(new IVec3(fmt("(%s/%s)", exp, s)));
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

    public IVec3 plus(int s) {
        return value(new IVec3(fmt("(%s+%s)", exp, s)));
    }

    public IVec3 minus(int s) {
        return value(new IVec3(fmt("(%s-%s)", exp, s)));
    }

    public IVec3 times(int s) {
        return value(new IVec3(fmt("(%s*%s)", exp, s)));
    }

    public IVec3 multiply(int s) {
        return value(new IVec3(fmt("(%s*%s)", exp, s)));
    }

    public IVec3 div(int s) {
        return value(new IVec3(fmt("(%s/%s)", exp, s)));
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

    public IVec3 rem(IVec3 d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public IVec3 mod(IVec3 d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public IVec3 remainder(IVec3 d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(IVec3 d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(IVec3 d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec3 rem(Int d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public IVec3 mod(Int d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public IVec3 remainder(Int d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec3 rem(int d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public IVec3 mod(int d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public IVec3 remainder(int d) {
        return value(new IVec3(fmt("(%s%%%s)", exp, d)));
    }

    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    public IVec3 and(IVec3 v) {
        return value(new IVec3(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(IVec3 v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec3 or(IVec3 v) {
        return value(new IVec3(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(IVec3 v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec3 xor(IVec3 v) {
        return value(new IVec3(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(IVec3 v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec3 leftShift(IVec3 v) {
        return value(new IVec3(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(IVec3 v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec3 rightShift(IVec3 v) {
        return value(new IVec3(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(IVec3 v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec3 and(Int v) {
        return value(new IVec3(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(Int v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec3 or(Int v) {
        return value(new IVec3(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(Int v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec3 xor(Int v) {
        return value(new IVec3(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(Int v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec3 leftShift(Int v) {
        return value(new IVec3(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(Int v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec3 rightShift(Int v) {
        return value(new IVec3(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(Int v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec3 and(int v) {
        return value(new IVec3(fmt("(%s&%s)", exp, v)));
    }

    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    public IVec3 or(int v) {
        return value(new IVec3(fmt("(%s|%s)", exp, v)));
    }

    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    public IVec3 xor(int v) {
        return value(new IVec3(fmt("(%s^%s)", exp, v)));
    }

    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    public IVec3 leftShift(int v) {
        return value(new IVec3(fmt("(%s<<%s)", exp, v)));
    }

    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    public IVec3 rightShift(int v) {
        return value(new IVec3(fmt("(%s>>%s)", exp, v)));
    }

    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    public IVec3 bitwiseNegate() {
        return value(new IVec3(fmt("(~%s)", exp)));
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
