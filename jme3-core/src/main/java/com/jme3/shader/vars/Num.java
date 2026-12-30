package com.jme3.shader.vars;

/**
 * Scalar numeric var, which supports arithmetic with Java numbers as well as with vars.
 *
 * @param <SELF> type of the var itself
 * @param <N> Java number type of literals
 */
public abstract class Num <SELF extends Num, N extends Number> extends MathVar<SELF> {

    /**
     * Creates a var.
     *
     * @param type GLSL type
     * @param exp GLSL expression naming the value
     */
    public Num(String type, String exp) {
        super(type, exp);
    }

    @Override
    public SELF declare() {
        return super.declare();
    }

    /**
     * Emits {@code this++;}.
     *
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF increment() {
        emit("%s++;", exp);
        return (SELF)this;
    }

    /**
     * Emits {@code this--;}.
     *
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF decrement() {
        emit("%s--;", exp);
        return (SELF)this;
    }

    /**
     * Returns {@code this++}.
     *
     * @return result
     */
    public SELF getAndIncrement() {
        return value(create(fmt("%s++", exp)));
    }

    /**
     * Returns {@code ++this}.
     *
     * @return result
     */
    public SELF incrementAndGet() {
        return value(create(fmt("++%s", exp)));
    }

    /**
     * Returns {@code this--}.
     *
     * @return result
     */
    public SELF getAndDecrement() {
        return value(create(fmt("%s--", exp)));
    }

    /**
     * Returns {@code --this}.
     *
     * @return result
     */
    public SELF decrementAndGet() {
        return value(create(fmt("--%s", exp)));
    }

    /**
     * Kotlin's {@code a++} and {@code ++a}: increments this variable, which Kotlin then assigns
     * to itself. Use {@link #getAndIncrement()} for the value of {@code a++} in an expression.
     *
     * @return this
     */
    public SELF inc() {
        return increment();
    }

    /**
     * Kotlin's {@code a--} and {@code --a}: decrements this variable, which Kotlin then assigns
     * to itself. Use {@link #getAndDecrement()} for the value of {@code a--} in an expression.
     *
     * @return this
     */
    public SELF dec() {
        return decrement();
    }

    /**
     * Returns {@code (this+n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF add(N n) {
        return value(create(fmt("(%s+%s)", exp, n)));
    }

    /**
     * Returns {@code (this-n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF sub(N n) {
        return value(create(fmt("(%s-%s)", exp, n)));
    }

    /**
     * Returns {@code (this*n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF mult(N n) {
        return value(create(fmt("(%s*%s)", exp, n)));
    }

    /**
     * Returns {@code (this+n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF plus(N n) {
        return value(create(fmt("(%s+%s)", exp, n)));
    }

    /**
     * Returns {@code (this-n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF minus(N n) {
        return value(create(fmt("(%s-%s)", exp, n)));
    }

    /**
     * Returns {@code (this*n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF times(N n) {
        return value(create(fmt("(%s*%s)", exp, n)));
    }

    /**
     * Returns {@code (this/n)}.
     *
     * @param n operand
     * @return result
     */
    public SELF div(N n) {
        return value(create(fmt("(%s/%s)", exp, n)));
    }

    /**
     * Emits {@code this+=n;}.
     *
     * @param n operand
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF addLocal(N n) {
        emit("%s+=%s;", exp, n);
        return (SELF)this;
    }

    /**
     * Emits {@code this-=n;}.
     *
     * @param n operand
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF subLocal(N n) {
        emit("%s-=%s;", exp, n);
        return (SELF)this;
    }

    /**
     * Emits {@code this*=n;}.
     *
     * @param n operand
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF multLocal(N n) {
        emit("%s*=%s;", exp, n);
        return (SELF)this;
    }

    /**
     * Emits {@code this/=n;}.
     *
     * @param n operand
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF divLocal(N n) {
        emit("%s/=%s;", exp, n);
        return (SELF)this;
    }

    /**
     * Emits {@code this+=n;}.
     *
     * @param n operand
     */
    public void plusAssign(N n) {
        emit("%s+=%s;", exp, n);
    }

    /**
     * Emits {@code this-=n;}.
     *
     * @param n operand
     */
    public void minusAssign(N n) {
        emit("%s-=%s;", exp, n);
    }

    /**
     * Emits {@code this*=n;}.
     *
     * @param n operand
     */
    public void timesAssign(N n) {
        emit("%s*=%s;", exp, n);
    }

    /**
     * Emits {@code this/=n;}.
     *
     * @param n operand
     */
    public void divAssign(N n) {
        emit("%s/=%s;", exp, n);
    }

    /**
     * Returns {@code (this==n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool eq(N n) {
        return value(new Bool(fmt("(%s==%s)", exp, n)));
    }

    /**
     * Returns {@code (this==n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool eq(SELF n) {
        return value(new Bool(fmt("(%s==%s)", exp, n)));
    }

    /**
     * Returns {@code (this<n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool lt(N n) {
        return value(new Bool(fmt("(%s<%s)", exp, n)));
    }

    /**
     * Returns {@code (this<n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool lt(SELF n) {
        return value(new Bool(fmt("(%s<%s)", exp, n)));
    }

    /**
     * Returns {@code (this<=n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool lte(N n) {
        return value(new Bool(fmt("(%s<=%s)", exp, n)));
    }

    /**
     * Returns {@code (this<=n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool lte(SELF n) {
        return value(new Bool(fmt("(%s<=%s)", exp, n)));
    }

    /**
     * Returns {@code (this>n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool gt(N n) {
        return value(new Bool(fmt("(%s>%s)", exp, n)));
    }

    /**
     * Returns {@code (this>n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool gt(SELF n) {
        return value(new Bool(fmt("(%s>%s)", exp, n)));
    }

    /**
     * Returns {@code (this>=n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool gte(N n) {
        return value(new Bool(fmt("(%s>=%s)", exp, n)));
    }

    /**
     * Returns {@code (this>=n)}.
     *
     * @param n operand
     * @return result
     */
    public Bool gte(SELF n) {
        return value(new Bool(fmt("(%s>=%s)", exp, n)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Kotlin and Groovy operator; same as {@link #times}.
     *
     * @param n operand
     * @return result
     */
    public SELF multiply(N n) {
        return times(n);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #timesAssign}.
     *
     * @param n operand
     */
    public void multiplyAssign(N n) {
        timesAssign(n);
    }

    /**
     * Groovy's {@code a++} and {@code ++a}: increments this variable, which Groovy then assigns
     * to itself. Use {@link #getAndIncrement()} for the value of {@code a++} in an expression.
     *
     * @return this
     */
    public SELF next() {
        return increment();
    }

    /**
     * Groovy's {@code a--} and {@code --a}: decrements this variable, which Groovy then assigns
     * to itself. Use {@link #getAndDecrement()} for the value of {@code a--} in an expression.
     *
     * @return this
     */
    public SELF previous() {
        return decrement();
    }

}
