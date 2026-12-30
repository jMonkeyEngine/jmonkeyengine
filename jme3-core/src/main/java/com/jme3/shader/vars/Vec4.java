package com.jme3.shader.vars;

/**
 * GLSL {@code vec4} var.
 */
public class Vec4 extends MathVar<Vec4> {

    /** GLSL name of the type. */
    public static final String TYPE = "vec4";

    /**
     * Constructs a zero vector.
     */
    public Vec4() {
        this("vec4(0.0)");
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(x,y,z,w)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public Vec4(float x, float y, float z, float w) {
        this(fmt("vec4(%f,%f,%f,%f)", x, y, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(x,y,z,w)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public Vec4(Flt x, Flt y, Flt z, Flt w) {
        this(fmt("vec4(%s,%s,%s,%s)", x, y, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(xy,z,w)}.
     *
     * @param xy x and y components
     * @param z z component
     * @param w w component
     */
    public Vec4(Vec2 xy, float z, float w) {
        this(fmt("vec4(%s,%f,%f)", xy, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(xy,z,w)}.
     *
     * @param xy x and y components
     * @param z z component
     * @param w w component
     */
    public Vec4(Vec2 xy, Flt z, Flt w) {
        this(fmt("vec4(%s,%s,%s)", xy, z, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(xyz,w)}.
     *
     * @param xyz x, y and z components
     * @param w w component
     */
    public Vec4(Vec3 xyz, float w) {
        this(fmt("vec4(%s,%f)", xyz, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(xyz,w)}.
     *
     * @param xyz x, y and z components
     * @param w w component
     */
    public Vec4(Vec3 xyz, Flt w) {
        this(fmt("vec4(%s,%s)", xyz, w));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec4(xyzw)}.
     *
     * @param xyzw components
     */
    public Vec4(Vec4 xyzw) {
        this(fmt("vec4(%s)", xyzw));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Vec4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Vec4 create(String exp) {
        return new Vec4(exp);
    }

    /**
     * Returns {@code this.x}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt x() {
        return new Flt(fmt("%s.x", exp));
    }

    /**
     * Returns {@code this.y}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt y() {
        return new Flt(fmt("%s.y", exp));
    }

    /**
     * Returns {@code this.z}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt z() {
        return new Flt(fmt("%s.z", exp));
    }

    /**
     * Returns {@code this.w}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt w() {
        return new Flt(fmt("%s.w", exp));
    }

    /**
     * Returns {@code this.r}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt r() {
        return new Flt(fmt("%s.r", exp));
    }

    /**
     * Returns {@code this.g}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt g() {
        return new Flt(fmt("%s.g", exp));
    }

    /**
     * Returns {@code this.b}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt b() {
        return new Flt(fmt("%s.b", exp));
    }

    /**
     * Returns {@code this.a}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Flt a() {
        return new Flt(fmt("%s.a", exp));
    }

    /**
     * Returns {@code this.xyz}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Vec3 xyz() {
        return new Vec3(fmt("%s.xyz", exp));
    }

    /**
     * Returns {@code this.xyz}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Vec3 rgb() {
        return new Vec3(fmt("%s.xyz", exp));
    }

    /**
     * Returns the swizzle of the given components, such as {@code this.xy}, which names them
     * directly, so writing it writes this var.
     *
     * @param x component letter: x, y, z, w, r, g, b or a
     * @param y component letter: x, y, z, w, r, g, b or a
     * @return var naming the swizzle
     */
    public Vec2 swizzle(char x, char y) {
        return new Vec2(fmt("%s.%c%c", exp, x, y));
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
    public Vec3 swizzle(char x, char y, char z) {
        return new Vec3(fmt("%s.%c%c%c", exp, x, y, z));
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
    public Vec4 swizzle(char x, char y, char z, char w) {
        return new Vec4(fmt("%s.%c%c%c%c", exp, x, y, z, w));
    }

    /**
     * Returns {@code ivec4(this)}.
     *
     * @return result
     */
    public IVec4 ivec4() {
        return value(new IVec4(fmt("ivec4(%s)", exp)));
    }

    /**
     * Returns {@code uvec4(this)}.
     *
     * @return result
     */
    public UVec4 uvec4() {
        return value(new UVec4(fmt("uvec4(%s)", exp)));
    }

    /**
     * Multiplies by a scalar.
     *
     * @param s scalar
     * @return this vector with every component multiplied by {@code s}
     */
    public Vec4 mult(Flt s) {
        return value(new Vec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Divides by a scalar.
     *
     * @param s scalar
     * @return this vector with every component divided by {@code s}
     */
    public Vec4 div(Flt s) {
        return value(new Vec4(fmt("(%s/%s)", exp, s)));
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
    public Vec4 plus(Flt s) {
        return value(new Vec4(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 minus(Flt s) {
        return value(new Vec4(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 times(Flt s) {
        return mult(s);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 multiply(Flt s) {
        return mult(s);
    }

    /**
     * Emits {@code this+=s;}.
     *
     * @param s scalar operand
     */
    public void plusAssign(Flt s) {
        emit("%s+=%s;", exp, s);
    }

    /**
     * Emits {@code this-=s;}.
     *
     * @param s scalar operand
     */
    public void minusAssign(Flt s) {
        emit("%s-=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(Flt s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code (this+s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 plus(float s) {
        return value(new Vec4(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 minus(float s) {
        return value(new Vec4(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 times(float s) {
        return value(new Vec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 multiply(float s) {
        return value(new Vec4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec4 div(float s) {
        return value(new Vec4(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Emits {@code this+=s;}.
     *
     * @param s scalar operand
     */
    public void plusAssign(float s) {
        emit("%s+=%s;", exp, s);
    }

    /**
     * Emits {@code this-=s;}.
     *
     * @param s scalar operand
     */
    public void minusAssign(float s) {
        emit("%s-=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(float s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 rem(Vec4 d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 mod(Vec4 d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 remainder(Vec4 d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remAssign(Vec4 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remainderAssign(Vec4 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 rem(Flt d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 mod(Flt d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 remainder(Flt d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remainderAssign(Flt d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 rem(float d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 mod(float d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec4 remainder(float d) {
        return value(new Vec4(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remainderAssign(float d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Returns {@code pow(this,e)}.
     *
     * @param e exponent
     * @return result
     */
    public Vec4 power(Vec4 e) {
        return value(new Vec4(fmt("pow(%s,%s)", exp, e)));
    }

    /**
     * Emits {@code this=pow(this,e);}.
     *
     * @param e exponent
     */
    public void powerAssign(Vec4 e) {
        emit("%s=pow(%s,%s);", exp, exp, e);
    }

    /**
     * Returns {@code pow(this,"vec4("+e+")")}.
     *
     * @param e exponent
     * @return result
     */
    public Vec4 power(Flt e) {
        return value(new Vec4(fmt("pow(%s,%s)", exp, "vec4("+e+")")));
    }

    /**
     * Emits {@code this=pow(this,"vec4("+e+")");}.
     *
     * @param e exponent
     */
    public void powerAssign(Flt e) {
        emit("%s=pow(%s,%s);", exp, exp, "vec4("+e+")");
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public Flt get(int i) {
        return new Flt(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Flt getAt(int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(int i, Flt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(int i, Flt c) {
        set(i, c);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(int i, float c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(int i, float c) {
        set(i, c);
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public Flt get(Int i) {
        return new Flt(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Flt getAt(Int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(Int i, Flt c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(Int i, Flt c) {
        set(i, c);
    }

    /**
     * Emits {@code this[i]=c;}.
     *
     * @param i index
     * @param c component value
     */
    public void set(Int i, float c) {
        emit("%s[%s]=%s;", exp, i, c);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param c component value
     */
    public void putAt(Int i, float c) {
        set(i, c);
    }

}
