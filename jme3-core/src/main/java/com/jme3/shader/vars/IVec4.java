package com.jme3.shader.vars;

/**
 * GLSL {@code ivec4} var.
 */
public final class IVec4 extends MathVar<IVec4> {

    /** GLSL name of the type. */
    public static final String TYPE = "ivec4";

    /**
     * Creates a new variable holding {@code ivec4()}.
     */
    public IVec4() {
        this("ivec4()");
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(x,y,z,w)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public IVec4(int x, int y, int z, int w) {
        this(fmt("ivec4(%d,%d,%d,%d)", x, y, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(x,y,z,w)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public IVec4(Int x, Int y, Int z, Int w) {
        this(fmt("ivec4(%s,%s,%s,%s)", x, y, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(xy,z,w)}.
     *
     * @param xy x and y components
     * @param z z component
     * @param w w component
     */
    public IVec4(IVec2 xy, int z, int w) {
        this(fmt("ivec4(%s,%d,%d)", xy, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(xy,z,w)}.
     *
     * @param xy x and y components
     * @param z z component
     * @param w w component
     */
    public IVec4(IVec2 xy, Int z, Int w) {
        this(fmt("ivec4(%s,%s,%s)", xy, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(xyz,w)}.
     *
     * @param xyz x, y and z components
     * @param w w component
     */
    public IVec4(IVec3 xyz, int w) {
        this(fmt("ivec4(%s,%d)", xyz, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(xyz,w)}.
     *
     * @param xyz x, y and z components
     * @param w w component
     */
    public IVec4(IVec3 xyz, Int w) {
        this(fmt("ivec4(%s,%s)", xyz, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code ivec4(xyzw)}.
     *
     * @param xyzw components
     */
    public IVec4(IVec4 xyzw) {
        this(fmt("ivec4(%s)", xyzw));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public IVec4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public IVec4 create(String exp) {
        return new IVec4(exp);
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
     * Returns {@code this.z}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int z() {
        return new Int(fmt("%s.z", exp));
    }

    /**
     * Returns {@code this.w}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int w() {
        return new Int(fmt("%s.w", exp));
    }

    /**
     * Returns {@code this.r}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int r() {
        return new Int(fmt("%s.r", exp));
    }

    /**
     * Returns {@code this.g}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int g() {
        return new Int(fmt("%s.g", exp));
    }

    /**
     * Returns {@code this.b}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int b() {
        return new Int(fmt("%s.b", exp));
    }

    /**
     * Returns {@code this.a}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Int a() {
        return new Int(fmt("%s.a", exp));
    }

    /**
     * Returns the swizzle of the given components, such as {@code this.xy}, which names them
     * directly, so writing it writes this var.
     *
     * @param x component letter: x, y, z, w, r, g, b or a
     * @param y component letter: x, y, z, w, r, g, b or a
     * @return var naming the swizzle
     */
    public IVec2 swizzle(char x, char y) {
        return new IVec2(fmt("%s.%c%c", exp, x, y));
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
    public IVec3 swizzle(char x, char y, char z) {
        return new IVec3(fmt("%s.%c%c%c", exp, x, y, z));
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
    public IVec4 swizzle(char x, char y, char z, char w) {
        return new IVec4(fmt("%s.%c%c%c%c", exp, x, y, z, w));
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
     * Returns {@code uvec4(this)}.
     *
     * @return result
     */
    public UVec4 uvec4() {
        return value(new UVec4(fmt("uvec4(%s)", exp)));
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
    public IVec4 plus(Int s) {
        return value(new IVec4(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 minus(Int s) {
        return value(new IVec4(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 times(Int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 multiply(Int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 div(Int s) {
        return value(new IVec4(fmt("(%s/%s)", exp, s)));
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
    public IVec4 plus(int s) {
        return value(new IVec4(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 minus(int s) {
        return value(new IVec4(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 times(int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 multiply(int s) {
        return value(new IVec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public IVec4 div(int s) {
        return value(new IVec4(fmt("(%s/%s)", exp, s)));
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
    public IVec4 rem(IVec4 d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 mod(IVec4 d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 remainder(IVec4 d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(IVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(IVec4 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 rem(Int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 mod(Int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 remainder(Int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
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
    public IVec4 rem(int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 mod(int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public IVec4 remainder(int d) {
        return value(new IVec4(fmt("(%s%%%s)", exp, d)));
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
    public IVec4 and(IVec4 v) {
        return value(new IVec4(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(IVec4 v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec4 or(IVec4 v) {
        return value(new IVec4(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(IVec4 v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec4 xor(IVec4 v) {
        return value(new IVec4(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(IVec4 v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec4 leftShift(IVec4 v) {
        return value(new IVec4(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(IVec4 v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec4 rightShift(IVec4 v) {
        return value(new IVec4(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(IVec4 v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public IVec4 and(Int v) {
        return value(new IVec4(fmt("(%s&%s)", exp, v)));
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
    public IVec4 or(Int v) {
        return value(new IVec4(fmt("(%s|%s)", exp, v)));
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
    public IVec4 xor(Int v) {
        return value(new IVec4(fmt("(%s^%s)", exp, v)));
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
    public IVec4 leftShift(Int v) {
        return value(new IVec4(fmt("(%s<<%s)", exp, v)));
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
    public IVec4 rightShift(Int v) {
        return value(new IVec4(fmt("(%s>>%s)", exp, v)));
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
    public IVec4 and(int v) {
        return value(new IVec4(fmt("(%s&%s)", exp, v)));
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
    public IVec4 or(int v) {
        return value(new IVec4(fmt("(%s|%s)", exp, v)));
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
    public IVec4 xor(int v) {
        return value(new IVec4(fmt("(%s^%s)", exp, v)));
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
    public IVec4 leftShift(int v) {
        return value(new IVec4(fmt("(%s<<%s)", exp, v)));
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
    public IVec4 rightShift(int v) {
        return value(new IVec4(fmt("(%s>>%s)", exp, v)));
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
    public IVec4 bitwiseNegate() {
        return value(new IVec4(fmt("(~%s)", exp)));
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
