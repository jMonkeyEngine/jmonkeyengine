package com.jme3.shader.vars;

/**
 * GLSL {@code float} var.
 */
public class Flt extends Num<Flt, Float> {

    /** GLSL name of the type. */
    public static final String TYPE = "float";

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Flt(String exp) {
        super(TYPE, exp);
    }

    /**
     * Creates a new variable holding a float literal.
     *
     * @param f value
     */
    public Flt(float f) {
        this(Float.toString(f));
        materialize();
    }

    @Override
    public Flt create(String exp) {
        return new Flt(exp);
    }

    /**
     * Returns {@code int(this)}.
     *
     * @return result
     */
    public Int Int() {
        return value(new Int(fmt("int(%s)", exp)));
    }

    /**
     * Returns {@code (this+i)}.
     *
     * @param i index
     * @return result
     */
    public Flt add(Int i) {
        return value(new Flt(fmt("(%s+%s)", exp, i)));
    }

    /**
     * Returns {@code (this-i)}.
     *
     * @param i index
     * @return result
     */
    public Flt sub(Int i) {
        return value(new Flt(fmt("(%s-%s)", exp, i)));
    }

    /**
     * Returns {@code (this*i)}.
     *
     * @param i index
     * @return result
     */
    public Flt mult(Int i) {
        return value(new Flt(fmt("(%s*%s)", exp, i)));
    }

    /**
     * Returns {@code (this/i)}.
     *
     * @param i index
     * @return result
     */
    public Flt div(Int i) {
        return value(new Flt(fmt("(%s/%s)", exp, i)));
    }

    /**
     * Emits {@code this+=i;}.
     *
     * @param i operand
     * @return this
     */
    public Flt addLocal(Int i) {
        emit("%s+=%s;", exp, i);
        return this;
    }

    /**
     * Emits {@code this-=i;}.
     *
     * @param i operand
     * @return this
     */
    public Flt subLocal(Int i) {
        emit("%s-=%s;", exp, i);
        return this;
    }

    /**
     * Emits {@code this*=i;}.
     *
     * @param i operand
     * @return this
     */
    public Flt multLocal(Int i) {
        emit("%s*=%s;", exp, i);
        return this;
    }

    /**
     * Emits {@code this/=i;}.
     *
     * @param i operand
     * @return this
     */
    public Flt divLocal(Int i) {
        emit("%s/=%s;", exp, i);
        return this;
    }

    /**
     * Returns {@code mod(this,f)}.
     *
     * @param f operand
     * @return result
     */
    public Flt rem(Flt f) {
        return value(new Flt(fmt("mod(%s,%s)", exp, f)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Kotlin and Groovy operator; same as {@link #add}.
     *
     * @param v operand
     * @return result
     */
    public Flt plus(Int v) {
        return add(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sub}.
     *
     * @param v operand
     * @return result
     */
    public Flt minus(Int v) {
        return sub(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Flt times(Int v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Flt multiply(Int v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #addLocal}.
     *
     * @param v operand
     */
    public void plusAssign(Int v) {
        addLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #subLocal}.
     *
     * @param v operand
     */
    public void minusAssign(Int v) {
        subLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #multLocal}.
     *
     * @param v operand
     */
    public void timesAssign(Int v) {
        multLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #multLocal}.
     *
     * @param v operand
     */
    public void multiplyAssign(Int v) {
        multLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #divLocal}.
     *
     * @param v operand
     */
    public void divAssign(Int v) {
        divLocal(v);
    }

    /**
     * Returns {@code mod(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt mod(Flt n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    /**
     * Returns {@code mod(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt remainder(Flt n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    /**
     * Emits {@code this=mod(this,n);}.
     *
     * @param n operand
     */
    public void remAssign(Flt n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    /**
     * Emits {@code this=mod(this,n);}.
     *
     * @param n operand
     */
    public void remainderAssign(Flt n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    /**
     * Returns {@code pow(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt power(Flt n) {
        return value(new Flt(fmt("pow(%s,%s)", exp, n)));
    }

    /**
     * Emits {@code this=pow(this,n);}.
     *
     * @param n operand
     */
    public void powerAssign(Flt n) {
        emit("%s=pow(%s,%s);", exp, exp, n);
    }

    /**
     * Returns {@code mod(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt rem(Float n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    /**
     * Returns {@code mod(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt mod(Float n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    /**
     * Returns {@code mod(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt remainder(Float n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    /**
     * Emits {@code this=mod(this,n);}.
     *
     * @param n operand
     */
    public void remAssign(Float n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    /**
     * Emits {@code this=mod(this,n);}.
     *
     * @param n operand
     */
    public void remainderAssign(Float n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    /**
     * Returns {@code pow(this,n)}.
     *
     * @param n operand
     * @return result
     */
    public Flt power(Float n) {
        return value(new Flt(fmt("pow(%s,%s)", exp, n)));
    }

    /**
     * Emits {@code this=pow(this,n);}.
     *
     * @param n operand
     */
    public void powerAssign(Float n) {
        emit("%s=pow(%s,%s);", exp, exp, n);
    }

    // overridden with this class as the return type, which Kotlin requires of ++ and --
    @Override
    public Flt inc() {
        return super.inc();
    }

    @Override
    public Flt dec() {
        return super.dec();
    }

}
