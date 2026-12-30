package com.jme3.shader.vars;

/**
 * GLSL {@code uint} var.
 */
public class UInt extends Num<UInt, Integer> {

    /** GLSL name of the type. */
    public static final String TYPE = "uint";

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public UInt(String exp) {
        super(TYPE, exp);
    }

    /**
     * Creates a new variable holding a uint literal.
     *
     * @param i value, as an unsigned int
     */
    public UInt(int i) {
        this(Integer.toUnsignedString(i) + "u");
        materialize();
    }

    /**
     * Creates a new variable holding a copy of a uint.
     *
     * @param i value to copy
     */
    public UInt(UInt i) {
        this(i.toString());
        materialize();
    }

    @Override
    public UInt create(String exp) {
        return new UInt(exp);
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
     * Returns {@code int(this)}.
     *
     * @return result
     */
    public Int Int() {
        return value(new Int(fmt("int(%s)", exp)));
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt shiftLeft(int n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt shiftLeft(UInt n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt shiftRight(int n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt shiftRight(UInt n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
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
    public void shiftLeftLocal(UInt n) {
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
    public void shiftRightLocal(UInt n) {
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
    public UInt rem(UInt n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt remainder(UInt n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt mod(UInt n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Emits {@code this%=n;}.
     *
     * @param n operand
     */
    public void remAssign(UInt n) {
        emit("%s%%=%s;", exp, n);
    }

    /**
     * Emits {@code this%=n;}.
     *
     * @param n operand
     */
    public void remainderAssign(UInt n) {
        emit("%s%%=%s;", exp, n);
    }

    /**
     * Returns {@code (this&n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt and(UInt n) {
        return value(new UInt(fmt("(%s&%s)", exp, n)));
    }

    /**
     * Emits {@code this&=n;}.
     *
     * @param n operand
     */
    public void andAssign(UInt n) {
        emit("%s&=%s;", exp, n);
    }

    /**
     * Returns {@code (this|n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt or(UInt n) {
        return value(new UInt(fmt("(%s|%s)", exp, n)));
    }

    /**
     * Emits {@code this|=n;}.
     *
     * @param n operand
     */
    public void orAssign(UInt n) {
        emit("%s|=%s;", exp, n);
    }

    /**
     * Returns {@code (this^n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt xor(UInt n) {
        return value(new UInt(fmt("(%s^%s)", exp, n)));
    }

    /**
     * Emits {@code this^=n;}.
     *
     * @param n operand
     */
    public void xorAssign(UInt n) {
        emit("%s^=%s;", exp, n);
    }

    /**
     * Returns {@code (this<<n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt leftShift(UInt n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    /**
     * Emits {@code this<<=n;}.
     *
     * @param n operand
     */
    public void leftShiftAssign(UInt n) {
        emit("%s<<=%s;", exp, n);
    }

    /**
     * Returns {@code (this>>n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt rightShift(UInt n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
    }

    /**
     * Emits {@code this>>=n;}.
     *
     * @param n operand
     */
    public void rightShiftAssign(UInt n) {
        emit("%s>>=%s;", exp, n);
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt rem(int n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt remainder(int n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    /**
     * Returns {@code (this%n)}.
     *
     * @param n operand
     * @return result
     */
    public UInt mod(int n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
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
    public UInt and(int n) {
        return value(new UInt(fmt("(%s&%s)", exp, n)));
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
    public UInt or(int n) {
        return value(new UInt(fmt("(%s|%s)", exp, n)));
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
    public UInt xor(int n) {
        return value(new UInt(fmt("(%s^%s)", exp, n)));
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
    public UInt leftShift(int n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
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
    public UInt rightShift(int n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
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
    public UInt bitwiseNegate() {
        return value(new UInt(fmt("(~%s)", exp)));
    }

    // overridden with this class as the return type, which Kotlin requires of ++ and --
    @Override
    public UInt inc() {
        return super.inc();
    }

    @Override
    public UInt dec() {
        return super.dec();
    }

}
