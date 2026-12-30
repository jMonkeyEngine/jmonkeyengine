package com.jme3.shader.vars;

/**
 * GLSL {@code ivec2} var.
 */
public final class IVec2 extends MathVar<IVec2> {

    /** GLSL name of the type. */
    public static final String TYPE = "ivec2";

    /**
     * Creates a new variable holding {@code ivec2()}.
     */
    public IVec2() {
        this("ivec2()");
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec2(x,y)}.
     *
     * @param x x component
     * @param y y component
     */
    public IVec2(int x, int y) {
        this(fmt("ivec2(%d,%d)", x, y));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec2(x,y)}.
     *
     * @param x x component
     * @param y y component
     */
    public IVec2(Int x, Int y) {
        this(fmt("ivec2(%s,%s)", x, y));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public IVec2(String exp) {
        super(TYPE, exp);
    }

    @Override
    public IVec2 create(String exp) {
        return new IVec2(exp);
    }

    /**
     * Emits {@code this.x=x;}.
     *
     * @param x value
     * @return this
     */
    public IVec2 x(int x) {
        emit("%s.x=%d;", exp, x);
        return this;
    }

    /**
     * Emits {@code this.x=x;}.
     *
     * @param x value
     * @return this
     */
    public IVec2 x(Int x) {
        emit("%s.x=%s;", exp, x);
        return this;
    }

    /**
     * Emits {@code this.y=y;}.
     *
     * @param y value
     * @return this
     */
    public IVec2 y(int y) {
        emit("%s.y=%d;", exp, y);
        return this;
    }

    /**
     * Emits {@code this.y=y;}.
     *
     * @param y value
     * @return this
     */
    public IVec2 y(Int y) {
        emit("%s.y=%s;", exp, y);
        return this;
    }

    /**
     * Returns {@code this.x}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int x() {
        return new Int(fmt("%s.x", exp));
    }

    /**
     * Returns {@code this.y}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int y() {
        return new Int(fmt("%s.y", exp));
    }

    /**
     * Returns {@code this.xy}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public IVec2 xy() {
        return new IVec2(fmt("%s.xy", exp));
    }

    /**
     * Returns {@code this.yx}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public IVec2 yx() {
        return new IVec2(fmt("%s.yx", exp));
    }

    /**
     * Returns {@code ivec3(this,z)}.
     *
     * @param z z component
     * @return result
     */
    public IVec3 z(int z) {
        return value(new IVec3(fmt("ivec3(%s,%d)", exp, z)));
    }

    /**
     * Returns {@code ivec3(this,z)}.
     *
     * @param z z component
     * @return result
     */
    public IVec3 z(Int z) {
        return value(new IVec3(fmt("ivec3(%s,%s)", exp, z)));
    }

    /**
     * Returns {@code ivec4(this,z,w)}.
     *
     * @param z z component
     * @param w w component
     * @return result
     */
    public IVec4 zw(int z, int w) {
        return value(new IVec4(fmt("ivec4(%s,%d,%d)", exp, z, w)));
    }

    /**
     * Returns {@code ivec4(this,z,w)}.
     *
     * @param z z component
     * @param w w component
     * @return result
     */
    public IVec4 zw(Int z, Int w) {
        return value(new IVec4(fmt("ivec4(%s,%s,%s)", exp, z, w)));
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
     * Returns {@code uvec2(this)}.
     *
     * @return result
     */
    public UVec2 uvec2() {
        return value(new UVec2(fmt("uvec2(%s)", exp)));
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
    public IVec2 plus(Int s) {
        return value(new IVec2(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 minus(Int s) {
        return value(new IVec2(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 times(Int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 multiply(Int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 div(Int s) {
        return value(new IVec2(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Emits {@code this+=s;}.
     *
     * @param s scalar operand
     */
    public void plusAssign(Int s) {
        emit("%s+=%s;", exp, s);
    }

    /**
     * Emits {@code this-=s;}.
     *
     * @param s scalar operand
     */
    public void minusAssign(Int s) {
        emit("%s-=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(Int s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(Int s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(Int s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code (this+s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 plus(int s) {
        return value(new IVec2(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 minus(int s) {
        return value(new IVec2(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 times(int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 multiply(int s) {
        return value(new IVec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec2 div(int s) {
        return value(new IVec2(fmt("(%s/%s)", exp, s)));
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
    public IVec2 rem(IVec2 d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 mod(IVec2 d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 remainder(IVec2 d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(IVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(IVec2 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 rem(Int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 mod(Int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 remainder(Int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(Int d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 rem(int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 mod(int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec2 remainder(int d) {
        return value(new IVec2(fmt("(%s%%%s)", exp, d)));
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
    public IVec2 and(IVec2 v) {
        return value(new IVec2(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(IVec2 v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 or(IVec2 v) {
        return value(new IVec2(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(IVec2 v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 xor(IVec2 v) {
        return value(new IVec2(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(IVec2 v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 leftShift(IVec2 v) {
        return value(new IVec2(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(IVec2 v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 rightShift(IVec2 v) {
        return value(new IVec2(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(IVec2 v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 and(Int v) {
        return value(new IVec2(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(Int v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 or(Int v) {
        return value(new IVec2(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(Int v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 xor(Int v) {
        return value(new IVec2(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(Int v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 leftShift(Int v) {
        return value(new IVec2(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(Int v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 rightShift(Int v) {
        return value(new IVec2(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(Int v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec2 and(int v) {
        return value(new IVec2(fmt("(%s&%s)", exp, v)));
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
    public IVec2 or(int v) {
        return value(new IVec2(fmt("(%s|%s)", exp, v)));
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
    public IVec2 xor(int v) {
        return value(new IVec2(fmt("(%s^%s)", exp, v)));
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
    public IVec2 leftShift(int v) {
        return value(new IVec2(fmt("(%s<<%s)", exp, v)));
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
    public IVec2 rightShift(int v) {
        return value(new IVec2(fmt("(%s>>%s)", exp, v)));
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
    public IVec2 bitwiseNegate() {
        return value(new IVec2(fmt("(~%s)", exp)));
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public Int get(int i) {
        return new Int(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Int getAt(int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(int i, Int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(int i, Int c) {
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
    public Int get(Int i) {
        return new Int(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Int getAt(Int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(Int i, Int c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(Int i, Int c) {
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
