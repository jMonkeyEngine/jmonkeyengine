package com.jme3.shader.vars;

/**
 * GLSL {@code vec3} var.
 */
public class Vec3 extends MathVar<Vec3> {

    /** GLSL name of the type. */
    public static final String TYPE = "vec3";

    /**
     * Constructs a zero vector.
     */
    public Vec3() {
        this("vec3(0.0)");
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec3(x,y,z)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     */
    public Vec3(float x, float y, float z) {
        this(fmt("vec3(%f,%f,%f)", x, y, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec3(x,y,z)}.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     */
    public Vec3(Flt x, Flt y, Flt z) {
        this(fmt("vec3(%s,%s,%s)", x, y, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec3(xy,z)}.
     *
     * @param xy x and y components
     * @param z z component
     */
    public Vec3(Vec2 xy, float z) {
        this(fmt("vec3(%s,%f)", xy, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec3(xy,z)}.
     *
     * @param xy x and y components
     * @param z z component
     */
    public Vec3(Vec2 xy, Flt z) {
        this(fmt("vec3(%s,%s)", xy, z));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec3(xyz)}.
     *
     * @param xyz x, y and z components
     */
    public Vec3(Vec3 xyz) {
        this(fmt("vec3(%s)", xyz));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec3(xyz)}.
     *
     * @param xyz x, y and z components
     */
    public Vec3(Flt xyz) {
        this(fmt("vec3(%s)", xyz));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Vec3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Vec3 create(String exp) {
        return new Vec3(exp);
    }

    /**
     * Returns {@code dot(this,v)}.
     *
     * @param v operand
     * @return result
     */
    public Flt dot(Vec3 v) {
        return value(new Flt(fmt("dot(%s,%s)", exp, v)));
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
     * Returns {@code this.xyz}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Vec3 xyz() {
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
     * Returns {@code ivec3(this)}.
     *
     * @return result
     */
    public IVec3 ivec3() {
        return value(new IVec3(fmt("ivec3(%s)", exp)));
    }

    /**
     * Returns {@code uvec3(this)}.
     *
     * @return result
     */
    public UVec3 uvec3() {
        return value(new UVec3(fmt("uvec3(%s)", exp)));
    }

    /**
     * Returns {@code mix(this,v,factor)}.
     *
     * @param v operand
     * @param factor operand
     * @return result
     */
    public Vec3 mix(Vec3 v, Flt factor) {
        return value(new Vec3(fmt("mix(%s,%s,%s)", exp, v, factor)));
    }

    /**
     * Returns {@code normalize(this)}.
     *
     * @return result
     */
    public Vec3 normalize() {
        return value(new Vec3(fmt("normalize(%s)", exp)));
    }

    /**
     * Multiplies by a scalar.
     *
     * @param s scalar
     * @return this vector with every component multiplied by {@code s}
     */
    public Vec3 mult(Flt s) {
        return value(new Vec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Divides by a scalar.
     *
     * @param s scalar
     * @return this vector with every component divided by {@code s}
     */
    public Vec3 div(Flt s) {
        return value(new Vec3(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Negates the vector.
     *
     * @return this vector pointing the opposite way
     */
    public Vec3 negate() {
        return value(new Vec3(fmt("(-%s)", exp)));
    }

    public Vec3 unaryMinus() {
        return value(new Vec3(fmt("(-%s)", exp)));
    }

    /**
     * Returns {@code cross(this,v)}.
     *
     * @param v operand
     * @return result
     */
    public Vec3 cross(Vec3 v) {
        return value(new Vec3(fmt("cross(%s,%s)", exp, v)));
    }

    /**
     * Returns {@code length(this)}.
     *
     * @return result
     */
    public Flt length() {
        return value(new Flt(fmt("length(%s)", exp)));
    }

    /**
     * Fragment stages only.
     *
     * @return rate of change of this vector across the screen's x axis
     */
    public Vec3 dFdx() {
        return value(new Vec3(fmt("dFdx(%s)", exp)));
    }

    /**
     * Fragment stages only.
     *
     * @return rate of change of this vector across the screen's y axis
     */
    public Vec3 dFdy() {
        return value(new Vec3(fmt("dFdy(%s)", exp)));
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
    public Vec3 plus(Flt s) {
        return value(new Vec3(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 minus(Flt s) {
        return value(new Vec3(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 times(Flt s) {
        return mult(s);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 multiply(Flt s) {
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
    public Vec3 plus(float s) {
        return value(new Vec3(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 minus(float s) {
        return value(new Vec3(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 times(float s) {
        return value(new Vec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 multiply(float s) {
        return value(new Vec3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec3 div(float s) {
        return value(new Vec3(fmt("(%s/%s)", exp, s)));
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
    public Vec3 rem(Vec3 d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 mod(Vec3 d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 remainder(Vec3 d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remAssign(Vec3 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remainderAssign(Vec3 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 rem(Flt d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 mod(Flt d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 remainder(Flt d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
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
    public Vec3 rem(float d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 mod(float d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec3 remainder(float d) {
        return value(new Vec3(fmt("mod(%s,%s)", exp, d)));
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
    public Vec3 power(Vec3 e) {
        return value(new Vec3(fmt("pow(%s,%s)", exp, e)));
    }

    /**
     * Emits {@code this=pow(this,e);}.
     *
     * @param e exponent
     */
    public void powerAssign(Vec3 e) {
        emit("%s=pow(%s,%s);", exp, exp, e);
    }

    /**
     * Returns {@code pow(this,"vec3("+e+")")}.
     *
     * @param e exponent
     * @return result
     */
    public Vec3 power(Flt e) {
        return value(new Vec3(fmt("pow(%s,%s)", exp, "vec3("+e+")")));
    }

    /**
     * Emits {@code this=pow(this,"vec3("+e+")");}.
     *
     * @param e exponent
     */
    public void powerAssign(Flt e) {
        emit("%s=pow(%s,%s);", exp, exp, "vec3("+e+")");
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
