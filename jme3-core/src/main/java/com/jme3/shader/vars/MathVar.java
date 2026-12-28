package com.jme3.shader.vars;

public abstract class MathVar <SELF extends MathVar> extends AbstractVar<SELF> {

    public MathVar(String type, String exp) {
        super(type, exp);
    }

    @Override
    public abstract SELF create(String exp);

    public SELF add(SELF v) {
        return value(create(fmt("(%s+%s)", exp, v)));
    }

    public SELF sub(SELF v) {
        return value(create(fmt("(%s-%s)", exp, v)));
    }

    public SELF mult(SELF v) {
        return value(create(fmt("(%s*%s)", exp, v)));
    }

    public SELF div(SELF v) {
        return value(create(fmt("(%s/%s)", exp, v)));
    }

    public void addLocal(SELF v) {
        emit("%s+=%s;", exp, v);
    }

    public void subLocal(SELF v) {
        emit("%s-=%s;", exp, v);
    }

    public void multLocal(SELF v) {
        emit("%s*=%s;", exp, v);
    }

    public void divLocal(SELF v) {
        emit("%s/=%s;", exp, v);
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public SELF plus(SELF v) {
        return add(v);
    }

    public SELF minus(SELF v) {
        return sub(v);
    }

    public SELF times(SELF v) {
        return mult(v);
    }

    public SELF multiply(SELF v) {
        return mult(v);
    }

    public void plusAssign(SELF v) {
        addLocal(v);
    }

    public void minusAssign(SELF v) {
        subLocal(v);
    }

    public void timesAssign(SELF v) {
        multLocal(v);
    }

    public void multiplyAssign(SELF v) {
        multLocal(v);
    }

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

    public SELF positive() {
        return unaryPlus();
    }

}
