package com.jme3.shader.vars;

/**
 * Var supporting arithmetic with vars of its own type, through named methods and through Kotlin's
 * and Groovy's operator methods.
 *
 * @param <SELF> type of the var itself
 */
public abstract class MathVar <SELF extends MathVar> extends AbstractVar<SELF> {

    /**
     * Creates a var.
     *
     * @param type GLSL type
     * @param exp GLSL expression naming the value
     */
    public MathVar(String type, String exp) {
        super(type, exp);
    }

    @Override
    public abstract SELF create(String exp);

    /**
     * Returns {@code (this+v)}.
     *
     * @param v operand
     * @return result
     */
    public SELF add(SELF v) {
        return value(create(fmt("(%s+%s)", exp, v)));
    }

    /**
     * Returns {@code (this-v)}.
     *
     * @param v operand
     * @return result
     */
    public SELF sub(SELF v) {
        return value(create(fmt("(%s-%s)", exp, v)));
    }

    /**
     * Returns {@code (this*v)}.
     *
     * @param v operand
     * @return result
     */
    public SELF mult(SELF v) {
        return value(create(fmt("(%s*%s)", exp, v)));
    }

    /**
     * Returns {@code (this/v)}.
     *
     * @param v operand
     * @return result
     */
    public SELF div(SELF v) {
        return value(create(fmt("(%s/%s)", exp, v)));
    }

    /**
     * Emits {@code this+=v;}.
     *
     * @param v operand
     */
    public void addLocal(SELF v) {
        emit("%s+=%s;", exp, v);
    }

    /**
     * Emits {@code this-=v;}.
     *
     * @param v operand
     */
    public void subLocal(SELF v) {
        emit("%s-=%s;", exp, v);
    }

    /**
     * Emits {@code this*=v;}.
     *
     * @param v operand
     */
    public void multLocal(SELF v) {
        emit("%s*=%s;", exp, v);
    }

    /**
     * Emits {@code this/=v;}.
     *
     * @param v operand
     */
    public void divLocal(SELF v) {
        emit("%s/=%s;", exp, v);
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
    public SELF plus(SELF v) {
        return add(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sub}.
     *
     * @param v operand
     * @return result
     */
    public SELF minus(SELF v) {
        return sub(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public SELF times(SELF v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public SELF multiply(SELF v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #addLocal}.
     *
     * @param v operand
     */
    public void plusAssign(SELF v) {
        addLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #subLocal}.
     *
     * @param v operand
     */
    public void minusAssign(SELF v) {
        subLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #multLocal}.
     *
     * @param v operand
     */
    public void timesAssign(SELF v) {
        multLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #multLocal}.
     *
     * @param v operand
     */
    public void multiplyAssign(SELF v) {
        multLocal(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #divLocal}.
     *
     * @param v operand
     */
    public void divAssign(SELF v) {
        divLocal(v);
    }

    /**
     * Kotlin's and Groovy's unary minus, {@code -a}.
     *
     * @return this negated
     */
    public SELF unaryMinus() {
        return value(create(fmt("(-%s)", exp)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #unaryMinus}.
     *
     * @return result
     */
    public SELF negative() {
        return unaryMinus();
    }

    /**
     * Kotlin's and Groovy's unary plus, {@code +a}.
     *
     * @return this
     */
    @SuppressWarnings("unchecked")
    public SELF unaryPlus() {
        return (SELF)this;
    }

    /**
     * Kotlin and Groovy operator; same as {@link #unaryPlus}.
     *
     * @return result
     */
    public SELF positive() {
        return unaryPlus();
    }

}
