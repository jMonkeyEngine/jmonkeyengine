package com.jme3.shader.vars;

/**
 * GLSL {@code vec2} var.
 */
public final class Vec2 extends MathVar<Vec2> {

    /** GLSL name of the type. */
    public static final String TYPE = "vec2";

    /**
     * Constructs a zero vector.
     */
    public Vec2() {
         this("vec2(0.0)");
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec2(x,y)}.
     *
     * @param x x component
     * @param y y component
     */
    public Vec2(float x, float y) {
        this(fmt("vec2(%f,%f)", x, y));
        materialize();
    }

    /**
     * Creates a new variable holding {@code vec2(x,y)}.
     *
     * @param x x component
     * @param y y component
     */
    public Vec2(Flt x, Flt y) {
        this(fmt("vec2(%s,%s)", x, y));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Vec2(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Vec2 create(String exp) {
        return new Vec2(exp);
    }

    /**
     * Emits {@code this.x=x;}.
     *
     * @param x value
     * @return this
     */
    public Vec2 x(float x) {
        emit("%s.x=%f;", exp, x);
        return this;
    }

    /**
     * Emits {@code this.x=x;}.
     *
     * @param x value
     * @return this
     */
    public Vec2 x(Flt x) {
        emit("%s.x=%s;", exp, x);
        return this;
    }

    /**
     * Emits {@code this.y=y;}.
     *
     * @param y value
     * @return this
     */
    public Vec2 y(float y) {
        emit("%s.y=%f;", exp, y);
        return this;
    }

    /**
     * Emits {@code this.y=y;}.
     *
     * @param y value
     * @return this
     */
    public Vec2 y(Flt y) {
        emit("%s.y=%s;", exp, y);
        return this;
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
     * Returns {@code this.xy}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Vec2 xy() {
        return new Vec2(fmt("%s.xy", exp));
    }

    /**
     * Returns {@code this.yx}, which names it directly, so writing it writes this var.
     *
     * @return var naming the component
     */
    public Vec2 yx() {
        return new Vec2(fmt("%s.yx", exp));
    }

    /**
     * Returns {@code vec3(this, z)}.
     *
     * @param z z component
     * @return result
     */
    public Vec3 z(float z) {
        return value(new Vec3(fmt("vec3(%s, %f)", exp, z)));
    }

    /**
     * Returns {@code vec3(this, z)}.
     *
     * @param z z component
     * @return result
     */
    public Vec3 z(Flt z) {
        return value(new Vec3(fmt("vec3(%s, %s)", exp, z)));
    }

    /**
     * Returns {@code vec4(this, z, w)}.
     *
     * @param z z component
     * @param w w component
     * @return result
     */
    public Vec4 zw(float z, float w) {
        return value(new Vec4(fmt("vec4(%s, %f, %f)", exp, z, w)));
    }

    /**
     * Returns {@code vec4(this, z, w)}.
     *
     * @param z z component
     * @param w w component
     * @return result
     */
    public Vec4 zw(Flt z, Flt w) {
        return value(new Vec4(fmt("vec4(%s, %s, %s)", exp, z, w)));
    }

    /**
     * Returns {@code ivec2(this)}.
     *
     * @return result
     */
    public IVec2 ivec2() {
        return value(new IVec2(fmt("ivec2(%s)", exp)));
    }

    /**
     * Returns {@code uvec2(this)}.
     *
     * @return result
     */
    public UVec2 uvec2() {
        return value(new UVec2(fmt("uvec2(%s)", exp)));
    }

    /**
     * Multiplies by a scalar.
     *
     * @param s scalar
     * @return this vector with every component multiplied by {@code s}
     */
    public Vec2 mult(Flt s) {
        return value(new Vec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Divides by a scalar.
     *
     * @param s scalar
     * @return this vector with every component divided by {@code s}
     */
    public Vec2 div(Flt s) {
        return value(new Vec2(fmt("(%s/%s)", exp, s)));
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
    public Vec2 plus(Flt s) {
        return value(new Vec2(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 minus(Flt s) {
        return value(new Vec2(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 times(Flt s) {
        return mult(s);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 multiply(Flt s) {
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
    public Vec2 plus(float s) {
        return value(new Vec2(fmt("(%s+%s)", exp, s)));
    }

    /**
     * Returns {@code (this-s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 minus(float s) {
        return value(new Vec2(fmt("(%s-%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 times(float s) {
        return value(new Vec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 multiply(float s) {
        return value(new Vec2(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Vec2 div(float s) {
        return value(new Vec2(fmt("(%s/%s)", exp, s)));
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
    public Vec2 rem(Vec2 d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 mod(Vec2 d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 remainder(Vec2 d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remAssign(Vec2 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Emits {@code this=mod(this,d);}.
     *
     * @param d divisor
     */
    public void remainderAssign(Vec2 d) {
        emit("%s=mod(%s,%s);", exp, exp, d);
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 rem(Flt d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 mod(Flt d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 remainder(Flt d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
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
    public Vec2 rem(float d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 mod(float d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
    }

    /**
     * Returns {@code mod(this,d)}.
     *
     * @param d divisor
     * @return result
     */
    public Vec2 remainder(float d) {
        return value(new Vec2(fmt("mod(%s,%s)", exp, d)));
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
    public Vec2 power(Vec2 e) {
        return value(new Vec2(fmt("pow(%s,%s)", exp, e)));
    }

    /**
     * Emits {@code this=pow(this,e);}.
     *
     * @param e exponent
     */
    public void powerAssign(Vec2 e) {
        emit("%s=pow(%s,%s);", exp, exp, e);
    }

    /**
     * Returns {@code pow(this,"vec2("+e+")")}.
     *
     * @param e exponent
     * @return result
     */
    public Vec2 power(Flt e) {
        return value(new Vec2(fmt("pow(%s,%s)", exp, "vec2("+e+")")));
    }

    /**
     * Emits {@code this=pow(this,"vec2("+e+")");}.
     *
     * @param e exponent
     */
    public void powerAssign(Flt e) {
        emit("%s=pow(%s,%s);", exp, exp, "vec2("+e+")");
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
