package com.jme3.shader.vars;

import com.jme3.shader.ShaderLogic;

import java.util.function.Supplier;

/**
 * GLSL {@code bool} var.
 */
public class Bool extends AbstractVar<Bool> {

    /** GLSL name of the type. */
    public static final String TYPE = "bool";

    /**
     * Creates a new variable holding a boolean literal.
     *
     * @param b value
     */
    public Bool(boolean b) {
        this(Boolean.toString(b));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Bool(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Bool create(String exp) {
        return new Bool(exp);
    }

    /**
     * Returns {@code (!this)}.
     *
     * @return result
     */
    public Bool not() {
        return value(new Bool(fmt("(!%s)", exp)));
    }

    /**
     * Both this and {@code b}. Both are evaluated, as {@code b} is made before this is called; use
     * {@link #andThen} if {@code b} must only be evaluated when this is true.
     *
     * @param b other condition
     * @return true if both are true
     */
    public Bool and(Bool b) {
        return value(new Bool(fmt("(%s&&%s)", exp, b)));
    }

    /**
     * Either this or {@code b}. Both are evaluated, as {@code b} is made before this is called; use
     * {@link #orElse} if {@code b} must only be evaluated when this is false.
     *
     * @param b other condition
     * @return true if either is true
     */
    public Bool or(Bool b) {
        return value(new Bool(fmt("(%s||%s)", exp, b)));
    }

    /**
     * Returns {@code (this==b)}.
     *
     * @param b operand
     * @return result
     */
    public Bool eq(Bool b) {
        return value(new Bool(fmt("(%s==%s)", exp, b)));
    }

    /**
     * Returns {@code (this!=b)}.
     *
     * @param b operand
     * @return result
     */
    public Bool neq(Bool b) {
        return value(new Bool(fmt("(%s!=%s)", exp, b)));
    }

    /**
     * Returns {@code (this^^b)}.
     *
     * @param b operand
     * @return result
     */
    public Bool xor(Bool b) {
        return value(new Bool(fmt("(%s^^%s)", exp, b)));
    }

    /**
     * Both this and the condition {@code b} makes, which is only evaluated if this is true, as
     * with {@code &&}. {@code b} may write statements, e.g. call shader functions, which are only
     * run if this is true.
     *
     * @param b makes the other condition
     * @return true if both are true
     */
    public Bool andThen(Supplier<Bool> b) {
        return shortCircuit(b, "%s");
    }

    /**
     * Either this or the condition {@code b} makes, which is only evaluated if this is false, as
     * with {@code ||}. {@code b} may write statements, e.g. call shader functions, which are only
     * run if this is false.
     *
     * @param b makes the other condition
     * @return true if either is true
     */
    public Bool orElse(Supplier<Bool> b) {
        return shortCircuit(b, "!%s");
    }

    private Bool shortCircuit(Supplier<Bool> b, String test) {
        ShaderLogic logic = ShaderLogic.get();
        if (logic == null || !logic.isEager()) {
            // written in place, where GLSL's own operator short circuits
            return new Bool(fmt(test.equals("%s") ? "(%s&&%s)" : "(%s||%s)", exp, b.get()));
        }
        Bool result = copy();
        emit("if(" + test + "){", result);
        emit("%s=%s;", result, b.get());
        emit("}");
        return result;
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Groovy's {@code ~a}, which this takes as {@code !a}, as Groovy's {@code !} cannot be
     * overloaded.
     *
     * @return this negated
     */
    public Bool bitwiseNegate() {
        return not();
    }

    /**
     * Emits {@code this=(this&&b);}.
     *
     * @param b operand
     */
    public void andAssign(Bool b) {
        emit("%s=(%s&&%s);", exp, exp, b);
    }

    /**
     * Emits {@code this=(this||b);}.
     *
     * @param b operand
     */
    public void orAssign(Bool b) {
        emit("%s=(%s||%s);", exp, exp, b);
    }

    /**
     * Emits {@code this=(this^^b);}.
     *
     * @param b operand
     */
    public void xorAssign(Bool b) {
        emit("%s=(%s^^%s);", exp, exp, b);
    }

}
