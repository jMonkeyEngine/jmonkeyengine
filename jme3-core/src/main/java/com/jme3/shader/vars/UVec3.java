package com.jme3.shader.vars;

/**
 * GLSL {@code uvec3} var.
 */
public class UVec3 extends MathVar<UVec3> {

    /** GLSL name of the type. */
    public static final String TYPE = "uvec3";

    /**
     * Creates a new variable holding {@code uvec3()}.
     */
    public UVec3() {
        this("uvec3()");
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec3(x,y,z)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     */
    public UVec3(int x, int y, int z) {
        this(fmt("uvec3(%d,%d,%d)", x, y, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec3(x,y,z)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     */
    public UVec3(UInt x, UInt y, UInt z) {
        this(fmt("uvec3(%s,%s,%s)", x, y, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec3(xy,z)}.
     *
     * @param xy x and y components
     * @param z z component
     */
    public UVec3(UVec2 xy, int z) {
        this(fmt("uvec3(%s,%d)", xy, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec3(xy,z)}.
     *
     * @param xy x and y components
     * @param z z component
     */
    public UVec3(UVec2 xy, UInt z) {
        this(fmt("uvec3(%s,%s)", xy, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code uvec3(xyz)}.
     *
     * @param xyz x, y and z components
     */
    public UVec3(UVec3 xyz) {
        this(fmt("uvec3(%s)", xyz));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public UVec3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public UVec3 create(String exp) {
        return new UVec3(exp);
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
     * Returns {@code vec3(this)}.
     *
     * @return result
     */
    public Vec3 vec3() {
        return value(new Vec3(fmt("vec3(%s)", exp)));
    }

    /**
     * Returns {@code ivec3(this)}.
     *
     * @return result
     */
    public IVec3 ivec3() {
        return value(new IVec3(fmt("ivec3(%s)", exp)));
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
    public UVec3 plus(UInt s) {
        return value(new UVec3(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 minus(UInt s) {
        return value(new UVec3(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 times(UInt s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 multiply(UInt s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 div(UInt s) {
        return value(new UVec3(fmt("(%s/%s)", exp, s)));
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
    public UVec3 plus(int s) {
        return value(new UVec3(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 minus(int s) {
        return value(new UVec3(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 times(int s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 multiply(int s) {
        return value(new UVec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public UVec3 div(int s) {
        return value(new UVec3(fmt("(%s/%s)", exp, s)));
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
    public UVec3 rem(UVec3 d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 mod(UVec3 d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 remainder(UVec3 d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remAssign(UVec3 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Emits {@code this%=d;}.
     *
     * @param d divisor
     */
    public void remainderAssign(UVec3 d) {
        emit("%s%%=%s;", exp, d);
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 rem(UInt d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 mod(UInt d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 remainder(UInt d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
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
    public UVec3 rem(int d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 mod(int d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
    }

    /**
     * Returns {@code (this%d)}.
     *
     * @param d divisor
     * @return result
     */
    public UVec3 remainder(int d) {
        return value(new UVec3(fmt("(%s%%%s)", exp, d)));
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
    public UVec3 and(UVec3 v) {
        return value(new UVec3(fmt("(%s&%s)", exp, v)));
    }

    /**
     * Emits {@code this&=v;}.
     *
     * @param v operand
     */
    public void andAssign(UVec3 v) {
        emit("%s&=%s;", exp, v);
    }

    /**
     * Returns {@code (this|v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec3 or(UVec3 v) {
        return value(new UVec3(fmt("(%s|%s)", exp, v)));
    }

    /**
     * Emits {@code this|=v;}.
     *
     * @param v operand
     */
    public void orAssign(UVec3 v) {
        emit("%s|=%s;", exp, v);
    }

    /**
     * Returns {@code (this^v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec3 xor(UVec3 v) {
        return value(new UVec3(fmt("(%s^%s)", exp, v)));
    }

    /**
     * Emits {@code this^=v;}.
     *
     * @param v operand
     */
    public void xorAssign(UVec3 v) {
        emit("%s^=%s;", exp, v);
    }

    /**
     * Returns {@code (this<<v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec3 leftShift(UVec3 v) {
        return value(new UVec3(fmt("(%s<<%s)", exp, v)));
    }

    /**
     * Emits {@code this<<=v;}.
     *
     * @param v operand
     */
    public void leftShiftAssign(UVec3 v) {
        emit("%s<<=%s;", exp, v);
    }

    /**
     * Returns {@code (this>>v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec3 rightShift(UVec3 v) {
        return value(new UVec3(fmt("(%s>>%s)", exp, v)));
    }

    /**
     * Emits {@code this>>=v;}.
     *
     * @param v operand
     */
    public void rightShiftAssign(UVec3 v) {
        emit("%s>>=%s;", exp, v);
    }

    /**
     * Returns {@code (this&v)}.
     *
     * @param v operand
     * @return result
     */
    public UVec3 and(UInt v) {
        return value(new UVec3(fmt("(%s&%s)", exp, v)));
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
    public UVec3 or(UInt v) {
        return value(new UVec3(fmt("(%s|%s)", exp, v)));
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
    public UVec3 xor(UInt v) {
        return value(new UVec3(fmt("(%s^%s)", exp, v)));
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
    public UVec3 leftShift(UInt v) {
        return value(new UVec3(fmt("(%s<<%s)", exp, v)));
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
    public UVec3 rightShift(UInt v) {
        return value(new UVec3(fmt("(%s>>%s)", exp, v)));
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
    public UVec3 and(int v) {
        return value(new UVec3(fmt("(%s&%s)", exp, v)));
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
    public UVec3 or(int v) {
        return value(new UVec3(fmt("(%s|%s)", exp, v)));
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
    public UVec3 xor(int v) {
        return value(new UVec3(fmt("(%s^%s)", exp, v)));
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
    public UVec3 leftShift(int v) {
        return value(new UVec3(fmt("(%s<<%s)", exp, v)));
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
    public UVec3 rightShift(int v) {
        return value(new UVec3(fmt("(%s>>%s)", exp, v)));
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
    public UVec3 bitwiseNegate() {
        return value(new UVec3(fmt("(~%s)", exp)));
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
