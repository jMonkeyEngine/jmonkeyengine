package com.jme3.shader.vars;

/**
 * GLSL {@code int} var.
 */
public class Int extends Num<Int, Integer> {

    /** GLSL name of the type. */
    public static final String TYPE = "int";

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Int(String exp) {
        super(TYPE, exp);
    }

    /**
     * Creates a new variable holding an int literal.
     *
     * @param i value
     */
    public Int(int i) {
        this(Integer.toString(i));
        materialize();
    }

    /**
     * Creates a new variable holding a copy of an int.
     *
     * @param i value to copy
     */
    public Int(Int i) {
        this(i.toString());
        materialize();
    }

    @Override
    public Int create(String exp) {
        return new Int(exp);
    }

    /**
     * Returns {@code float(this)}.
     *
     * @return result
     */
    public Flt flt() {
        return value(new Flt(fmt("float(%s)", exp)));
    }

    /**
     * Returns {@code uint(this)}.
     *
     * @return result
     */
    public UInt uint() {
        return value(new UInt(fmt("uint(%s)", exp)));
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public Int shiftLeft(int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public Int shiftLeft(Int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public Int shiftRight(int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public Int shiftRight(Int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public Int mod(int n) {
        return value(new Int(fmt("(%s%%%d)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public Int mod(Int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Emits {@code this<<=n;}.
     *
     * @param n operand
     */
    public void shiftLeftLocal(int n) {
        emit("%s<<=%s;", exp, n);
    }

    /**
     * Emits {@code this<<=n;}.
     *
     * @param n operand
     */
    public void shiftLeftLocal(Int n) {
        emit("%s<<=%s;", exp, n);
    }

    /**
     * Emits {@code this>>=n;}.
     *
     * @param n operand
     */
    public void shiftRightLocal(int n) {
        emit("%s>>=%s;", exp, n);
    }

    /**
     * Emits {@code this>>=n;}.
     *
     * @param n operand
     */
    public void shiftRightLocal(Int n) {
        emit("%s>>=%s;", exp, n);
    }

    /**
     * Returns {@code (this+f)}.
     *
     * @param f operand
     * @return result
     */
    public Flt add(Flt f) {
        return value(new Flt(fmt("(%s+%s)", exp, f)));
    }

    /**
     * Returns {@code (this-f)}.
     *
     * @param f operand
     * @return result
     */
    public Flt sub(Flt f) {
        return value(new Flt(fmt("(%s-%s)", exp, f)));
    }

    /**
     * Returns {@code (this*f)}.
     *
     * @param f operand
     * @return result
     */
    public Flt mult(Flt f) {
        return value(new Flt(fmt("(%s*%s)", exp, f)));
    }

    /**
     * Returns {@code (this/f)}.
     *
     * @param f operand
     * @return result
     */
    public Flt div(Flt f) {
        return value(new Flt(fmt("(%s/%s)", exp, f)));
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
    public Flt plus(Flt v) {
        return add(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #sub}.
     *
     * @param v operand
     * @return result
     */
    public Flt minus(Flt v) {
        return sub(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Flt times(Flt v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Flt multiply(Flt v) {
        return mult(v);
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public Int rem(Int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public Int remainder(Int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Emits {@code this%=n;}.
     *
     * @param n operand
     */
    public void remAssign(Int n) {
        emit("%s%%=%s;", exp, n);
    }

    /**
     * Emits {@code this%=n;}.
     *
     * @param n operand
     */
    public void remainderAssign(Int n) {
        emit("%s%%=%s;", exp, n);
    }

    /**
     * Returns {@code (this&n)}.
     *
     * @param n operand
     * @return result
     */
    public Int and(Int n) {
        return value(new Int(fmt("(%s&%s)", exp, n)));
    }

    /**
     * Emits {@code this&=n;}.
     *
     * @param n operand
     */
    public void andAssign(Int n) {
        emit("%s&=%s;", exp, n);
    }

    /**
     * Returns {@code (this|n)}.
     *
     * @param n operand
     * @return result
     */
    public Int or(Int n) {
        return value(new Int(fmt("(%s|%s)", exp, n)));
    }

    /**
     * Emits {@code this|=n;}.
     *
     * @param n operand
     */
    public void orAssign(Int n) {
        emit("%s|=%s;", exp, n);
    }

    /**
     * Returns {@code (this^n)}.
     *
     * @param n operand
     * @return result
     */
    public Int xor(Int n) {
        return value(new Int(fmt("(%s^%s)", exp, n)));
    }

    /**
     * Emits {@code this^=n;}.
     *
     * @param n operand
     */
    public void xorAssign(Int n) {
        emit("%s^=%s;", exp, n);
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public Int leftShift(Int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Emits {@code this<<=n;}.
     *
     * @param n operand
     */
    public void leftShiftAssign(Int n) {
        emit("%s<<=%s;", exp, n);
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public Int rightShift(Int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    /**
     * Emits {@code this>>=n;}.
     *
     * @param n operand
     */
    public void rightShiftAssign(Int n) {
        emit("%s>>=%s;", exp, n);
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public Int rem(int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public Int remainder(int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Emits {@code this%=n;}.
     *
     * @param n operand
     */
    public void remAssign(int n) {
        emit("%s%%=%s;", exp, n);
    }

    /**
     * Emits {@code this%=n;}.
     *
     * @param n operand
     */
    public void remainderAssign(int n) {
        emit("%s%%=%s;", exp, n);
    }

    /**
     * Returns {@code (this&n)}.
     *
     * @param n operand
     * @return result
     */
    public Int and(int n) {
        return value(new Int(fmt("(%s&%s)", exp, n)));
    }

    /**
     * Emits {@code this&=n;}.
     *
     * @param n operand
     */
    public void andAssign(int n) {
        emit("%s&=%s;", exp, n);
    }

    /**
     * Returns {@code (this|n)}.
     *
     * @param n operand
     * @return result
     */
    public Int or(int n) {
        return value(new Int(fmt("(%s|%s)", exp, n)));
    }

    /**
     * Emits {@code this|=n;}.
     *
     * @param n operand
     */
    public void orAssign(int n) {
        emit("%s|=%s;", exp, n);
    }

    /**
     * Returns {@code (this^n)}.
     *
     * @param n operand
     * @return result
     */
    public Int xor(int n) {
        return value(new Int(fmt("(%s^%s)", exp, n)));
    }

    /**
     * Emits {@code this^=n;}.
     *
     * @param n operand
     */
    public void xorAssign(int n) {
        emit("%s^=%s;", exp, n);
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public Int leftShift(int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Emits {@code this<<=n;}.
     *
     * @param n operand
     */
    public void leftShiftAssign(int n) {
        emit("%s<<=%s;", exp, n);
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public Int rightShift(int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    /**
     * Emits {@code this>>=n;}.
     *
     * @param n operand
     */
    public void rightShiftAssign(int n) {
        emit("%s>>=%s;", exp, n);
    }

    /**
     * Returns {@code (~this)}.
     *
     * @return result
     */
    public Int bitwiseNegate() {
        return value(new Int(fmt("(~%s)", exp)));
    }

    // overridden with this class as the return type, which Kotlin requires of ++ and --
    @Override
    public Int inc() {
        return super.inc();
    }

    @Override
    public Int dec() {
        return super.dec();
    }

}
