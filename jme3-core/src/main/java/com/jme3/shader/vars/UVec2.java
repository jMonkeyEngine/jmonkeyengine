package com.jme3.shader.vars;

/**
 * GLSL {@code uvec2} var.
 */
public final class UVec2 extends MathVar<UVec2> {

    /** GLSL name of the type. */
    public static final String TYPE = "uvec2";

    /**
     * Creates a new variable holding {@code uvec2()}.
     */
    public UVec2() {
        this("uvec2()");
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec2(x,y)}.
     *
     * @param x x component
     * @param y y component
     */
    public UVec2(int x, int y) {
        this(fmt("uvec2(%d,%d)", x, y));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec2(x,y)}.
     *
     * @param x x component
     * @param y y component
     */
    public UVec2(UInt x, UInt y) {
        this(fmt("uvec2(%s,%s)", x, y));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public UVec2(String exp) {
        super(TYPE, exp);
    }

    @Override
    public UVec2 create(String exp) {
        return new UVec2(exp);
    }

    /**
     * Emits {@code this.x=x;}.
     *
     * @param x value
     * @return this
     */
    public UVec2 x(int x) {
        emit("%s.x=%d;", exp, x);
        return this;
    }

    /**
     * Emits {@code this.x=x;}.
     *
     * @param x value
     * @return this
     */
    public UVec2 x(UInt x) {
        emit("%s.x=%s;", exp, x);
        return this;
    }

    /**
     * Emits {@code this.y=y;}.
     *
     * @param y value
     * @return this
     */
    public UVec2 y(int y) {
        emit("%s.y=%d;", exp, y);
        return this;
    }

    /**
     * Emits {@code this.y=y;}.
     *
     * @param y value
     * @return this
     */
    public UVec2 y(UInt y) {
        emit("%s.y=%s;", exp, y);
        return this;
    }

    /**
     * Returns {@code this.x}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt x() {
        return new UInt(fmt("%s.x", exp));
    }

    /**
     * Returns {@code this.y}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt y() {
        return new UInt(fmt("%s.y", exp));
    }

    /**
     * Returns {@code this.xy}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UVec2 xy() {
        return new UVec2(fmt("%s.xy", exp));
    }

    /**
     * Returns {@code this.yx}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UVec2 yx() {
        return new UVec2(fmt("%s.yx", exp));
    }

    /**
     * Returns {@code uvec3(this,z)}.
     *
     * @param z z component
     * @return result
     */
    public UVec3 z(int z) {
        return value(new UVec3(fmt("uvec3(%s,%d)", exp, z)));
    }

    /**
     * Returns {@code uvec3(this,z)}.
     *
     * @param z z component
     * @return result
     */
    public UVec3 z(UInt z) {
        return value(new UVec3(fmt("uvec3(%s,%s)", exp, z)));
    }

    /**
     * Returns {@code uvec4(this,z,w)}.
     *
     * @param z z component
     * @param w w component
     * @return result
     */
    public UVec4 zw(int z, int w) {
        return value(new UVec4(fmt("uvec4(%s,%d,%d)", exp, z, w)));
    }

    /**
     * Returns {@code uvec4(this,z,w)}.
     *
     * @param z z component
     * @param w w component
     * @return result
     */
    public UVec4 zw(UInt z, UInt w) {
        return value(new UVec4(fmt("uvec4(%s,%s,%s)", exp, z, w)));
    }

    /**
     * Returns {@code vec2(this)}.
     *
     * @return result
     */
    public Vec2 vec2() {
        return value(new Vec2(fmt("vec2(%s)", exp)));
    }

    /**
     * Returns {@code ivec2(this)}.
     *
     * @return result
     */
    public IVec2 ivec2() {
        return value(new IVec2(fmt("ivec2(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Returns {@code (this+s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 plus(UInt s) {
        return value(new UVec2(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 minus(UInt s) {
        return value(new UVec2(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 times(UInt s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 multiply(UInt s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 div(UInt s) {
        return value(new UVec2(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Emits {@code this+=s;}.
     *
     * @param s scalar operand
     */
    public void plusAssign(UInt s) {
        emit("%s+=%s;", exp, s);
    }

    /**
     * Emits {@code this-=s;}.
     *
     * @param s scalar operand
     */
    public void minusAssign(UInt s) {
        emit("%s-=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(UInt s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(UInt s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(UInt s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code (this+s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 plus(int s) {
        return value(new UVec2(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 minus(int s) {
        return value(new UVec2(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 times(int s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 multiply(int s) {
        return value(new UVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec2 div(int s) {
        return value(new UVec2(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Emits {@code this+=s;}.
     *
     * @param s scalar operand
     */
    public void plusAssign(int s) {
        emit("%s+=%s;", exp, s);
    }

    /**
     * Emits {@code this-=s;}.
     *
     * @param s scalar operand
     */
    public void minusAssign(int s) {
        emit("%s-=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(int s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(int s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(int s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 rem(UVec2 d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 mod(UVec2 d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 remainder(UVec2 d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(UVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(UVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 rem(UInt d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 mod(UInt d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 remainder(UInt d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(UInt d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 rem(int d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 mod(int d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec2 remainder(int d) {
        return value(new UVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(int d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 and(UVec2 v) {
        return value(new UVec2(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(UVec2 v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 or(UVec2 v) {
        return value(new UVec2(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(UVec2 v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 xor(UVec2 v) {
        return value(new UVec2(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(UVec2 v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 leftShift(UVec2 v) {
        return value(new UVec2(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(UVec2 v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 rightShift(UVec2 v) {
        return value(new UVec2(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(UVec2 v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 and(UInt v) {
        return value(new UVec2(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(UInt v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 or(UInt v) {
        return value(new UVec2(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(UInt v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 xor(UInt v) {
        return value(new UVec2(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(UInt v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 leftShift(UInt v) {
        return value(new UVec2(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(UInt v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 rightShift(UInt v) {
        return value(new UVec2(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(UInt v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 and(int v) {
        return value(new UVec2(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(int v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 or(int v) {
        return value(new UVec2(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(int v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 xor(int v) {
        return value(new UVec2(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(int v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 leftShift(int v) {
        return value(new UVec2(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(int v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec2 rightShift(int v) {
        return value(new UVec2(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(int v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (~this)}.
     *
     * @return result
     */
    public UVec2 bitwiseNegate() {
        return value(new UVec2(fmt("(~%s)", exp)));
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public UInt get(int i) {
        return new UInt(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public UInt getAt(int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(int i, UInt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(int i, UInt c) {
        set(i, c);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(int i, int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(int i, int c) {
        set(i, c);
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public UInt get(Int i) {
        return new UInt(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public UInt getAt(Int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(Int i, UInt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(Int i, UInt c) {
        set(i, c);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(Int i, int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(Int i, int c) {
        set(i, c);
    }

}
