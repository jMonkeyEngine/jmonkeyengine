package com.jme3.shader.vars;

/**
 * GLSL {@code uvec4} var.
 */
public final class UVec4 extends MathVar<UVec4> {

    /** GLSL name of the type. */
    public static final String TYPE = "uvec4";

    /**
     * Creates a new variable holding {@code uvec4()}.
     */
    public UVec4() {
        this("uvec4()");
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(x,y,z,w)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public UVec4(int x, int y, int z, int w) {
        this(fmt("uvec4(%d,%d,%d,%d)", x, y, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(x,y,z,w)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public UVec4(UInt x, UInt y, UInt z, UInt w) {
        this(fmt("uvec4(%s,%s,%s,%s)", x, y, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(xy,z,w)}.
     *
     * @param xy x and y components
     * @param z z component
     * @param w w component
     */
    public UVec4(UVec2 xy, int z, int w) {
        this(fmt("uvec4(%s,%d,%d)", xy, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(xy,z,w)}.
     *
     * @param xy x and y components
     * @param z z component
     * @param w w component
     */
    public UVec4(UVec2 xy, UInt z, UInt w) {
        this(fmt("uvec4(%s,%s,%s)", xy, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(xyz,w)}.
     *
     * @param xyz x, y and z components
     * @param w w component
     */
    public UVec4(UVec3 xyz, int w) {
        this(fmt("uvec4(%s,%d)", xyz, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(xyz,w)}.
     *
     * @param xyz x, y and z components
     * @param w w component
     */
    public UVec4(UVec3 xyz, UInt w) {
        this(fmt("uvec4(%s,%s)", xyz, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec4(xyzw)}.
     *
     * @param xyzw components
     */
    public UVec4(UVec4 xyzw) {
        this(fmt("uvec4(%s)", xyzw));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public UVec4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public UVec4 create(String exp) {
        return new UVec4(exp);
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
     * Returns {@code this.z}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt z() {
        return new UInt(fmt("%s.z", exp));
    }

    /**
     * Returns {@code this.w}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt w() {
        return new UInt(fmt("%s.w", exp));
    }

    /**
     * Returns {@code this.r}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt r() {
        return new UInt(fmt("%s.r", exp));
    }

    /**
     * Returns {@code this.g}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt g() {
        return new UInt(fmt("%s.g", exp));
    }

    /**
     * Returns {@code this.b}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt b() {
        return new UInt(fmt("%s.b", exp));
    }

    /**
     * Returns {@code this.a}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public UInt a() {
        return new UInt(fmt("%s.a", exp));
    }

    /**
     * Returns the swizzle of the given components, such as {@code this.xy}, which names them
     * directly, so writing it writes this var.
     *
     * @param x component letter: x, y, z, w, r, g, b or a
     * @param y component letter: x, y, z, w, r, g, b or a
     * @return var naming the swizzle
     */
    public UVec2 swizzle(char x, char y) {
        return new UVec2(fmt("%s.%c%c", exp, x, y));
    }

    /**
     * Returns the swizzle of the given components, such as {@code this.xy}, which names them
     * directly, so writing it writes this var.
     *
     * @param x component letter: x, y, z, w, r, g, b or a
     * @param y component letter: x, y, z, w, r, g, b or a
     * @param z component letter: x, y, z, w, r, g, b or a
     * @return var naming the swizzle
     */
    public UVec3 swizzle(char x, char y, char z) {
        return new UVec3(fmt("%s.%c%c%c", exp, x, y, z));
    }

    /**
     * Returns the swizzle of the given components, such as {@code this.xy}, which names them
     * directly, so writing it writes this var.
     *
     * @param x component letter: x, y, z, w, r, g, b or a
     * @param y component letter: x, y, z, w, r, g, b or a
     * @param z component letter: x, y, z, w, r, g, b or a
     * @param w component letter: x, y, z, w, r, g, b or a
     * @return var naming the swizzle
     */
    public UVec4 swizzle(char x, char y, char z, char w) {
        return new UVec4(fmt("%s.%c%c%c%c", exp, x, y, z, w));
    }

    /**
     * Returns {@code vec4(this)}.
     *
     * @return result
     */
    public Vec4 vec4() {
        return value(new Vec4(fmt("vec4(%s)", exp)));
    }

    /**
     * Returns {@code ivec4(this)}.
     *
     * @return result
     */
    public IVec4 ivec4() {
        return value(new IVec4(fmt("ivec4(%s)", exp)));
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
    public UVec4 plus(UInt s) {
        return value(new UVec4(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 minus(UInt s) {
        return value(new UVec4(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 times(UInt s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 multiply(UInt s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 div(UInt s) {
        return value(new UVec4(fmt("(%s/%s)", exp, s)));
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
    public UVec4 plus(int s) {
        return value(new UVec4(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 minus(int s) {
        return value(new UVec4(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 times(int s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 multiply(int s) {
        return value(new UVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec4 div(int s) {
        return value(new UVec4(fmt("(%s/%s)", exp, s)));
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
    public UVec4 rem(UVec4 d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 mod(UVec4 d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 remainder(UVec4 d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(UVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(UVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 rem(UInt d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 mod(UInt d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 remainder(UInt d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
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
    public UVec4 rem(int d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 mod(int d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec4 remainder(int d) {
        return value(new UVec4(fmt("(%s%%%s)", exp, d)));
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
    public UVec4 and(UVec4 v) {
        return value(new UVec4(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(UVec4 v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec4 or(UVec4 v) {
        return value(new UVec4(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(UVec4 v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec4 xor(UVec4 v) {
        return value(new UVec4(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(UVec4 v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec4 leftShift(UVec4 v) {
        return value(new UVec4(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(UVec4 v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec4 rightShift(UVec4 v) {
        return value(new UVec4(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(UVec4 v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec4 and(UInt v) {
        return value(new UVec4(fmt("(%s&%s)", exp, v)));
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
    public UVec4 or(UInt v) {
        return value(new UVec4(fmt("(%s|%s)", exp, v)));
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
    public UVec4 xor(UInt v) {
        return value(new UVec4(fmt("(%s^%s)", exp, v)));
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
    public UVec4 leftShift(UInt v) {
        return value(new UVec4(fmt("(%s<<%s)", exp, v)));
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
    public UVec4 rightShift(UInt v) {
        return value(new UVec4(fmt("(%s>>%s)", exp, v)));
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
    public UVec4 and(int v) {
        return value(new UVec4(fmt("(%s&%s)", exp, v)));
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
    public UVec4 or(int v) {
        return value(new UVec4(fmt("(%s|%s)", exp, v)));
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
    public UVec4 xor(int v) {
        return value(new UVec4(fmt("(%s^%s)", exp, v)));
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
    public UVec4 leftShift(int v) {
        return value(new UVec4(fmt("(%s<<%s)", exp, v)));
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
    public UVec4 rightShift(int v) {
        return value(new UVec4(fmt("(%s>>%s)", exp, v)));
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
    public UVec4 bitwiseNegate() {
        return value(new UVec4(fmt("(~%s)", exp)));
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
