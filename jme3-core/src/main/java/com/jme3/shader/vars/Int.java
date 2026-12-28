package com.jme3.shader.vars;

public class Int extends Num<Int, Integer> {

    public static final String TYPE = "int";

    public Int(String exp) {
        super(TYPE, exp);
    }

    public Int(int i) {
        this(Integer.toString(i));
        materialize();
    }

    public Int(Int i) {
        this(i.toString());
        materialize();
    }

    @Override
    public Int create(String exp) {
        return new Int(exp);
    }

    public Flt flt() {
        return value(new Flt(fmt("float(%s)", exp)));
    }

    public UInt uint() {
        return value(new UInt(fmt("uint(%s)", exp)));
    }

    public Int shiftLeft(int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    public Int shiftLeft(Int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    public Int shiftRight(int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    public Int shiftRight(Int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    public Int mod(int n) {
        return value(new Int(fmt("(%s%%%d)", exp, n)));
    }

    public Int mod(Int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    public void shiftLeftLocal(int n) {
        emit("%s<<=%s;", exp, n);
    }

    public void shiftLeftLocal(Int n) {
        emit("%s<<=%s;", exp, n);
    }

    public void shiftRightLocal(int n) {
        emit("%s>>=%s;", exp, n);
    }

    public void shiftRightLocal(Int n) {
        emit("%s>>=%s;", exp, n);
    }

    public Flt add(Flt f) {
        return value(new Flt(fmt("(%s+%s)", exp, f)));
    }

    public Flt sub(Flt f) {
        return value(new Flt(fmt("(%s-%s)", exp, f)));
    }

    public Flt mult(Flt f) {
        return value(new Flt(fmt("(%s*%s)", exp, f)));
    }

    public Flt div(Flt f) {
        return value(new Flt(fmt("(%s/%s)", exp, f)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Flt plus(Flt v) {
        return add(v);
    }

    public Flt minus(Flt v) {
        return sub(v);
    }

    public Flt times(Flt v) {
        return mult(v);
    }

    public Flt multiply(Flt v) {
        return mult(v);
    }

    public Int rem(Int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    public Int remainder(Int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    public void remAssign(Int n) {
        emit("%s%%=%s;", exp, n);
    }

    public void remainderAssign(Int n) {
        emit("%s%%=%s;", exp, n);
    }

    public Int and(Int n) {
        return value(new Int(fmt("(%s&%s)", exp, n)));
    }

    public void andAssign(Int n) {
        emit("%s&=%s;", exp, n);
    }

    public Int or(Int n) {
        return value(new Int(fmt("(%s|%s)", exp, n)));
    }

    public void orAssign(Int n) {
        emit("%s|=%s;", exp, n);
    }

    public Int xor(Int n) {
        return value(new Int(fmt("(%s^%s)", exp, n)));
    }

    public void xorAssign(Int n) {
        emit("%s^=%s;", exp, n);
    }

    public Int leftShift(Int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    public void leftShiftAssign(Int n) {
        emit("%s<<=%s;", exp, n);
    }

    public Int rightShift(Int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    public void rightShiftAssign(Int n) {
        emit("%s>>=%s;", exp, n);
    }

    public Int rem(int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    public Int remainder(int n) {
        return value(new Int(fmt("(%s%%%s)", exp, n)));
    }

    public void remAssign(int n) {
        emit("%s%%=%s;", exp, n);
    }

    public void remainderAssign(int n) {
        emit("%s%%=%s;", exp, n);
    }

    public Int and(int n) {
        return value(new Int(fmt("(%s&%s)", exp, n)));
    }

    public void andAssign(int n) {
        emit("%s&=%s;", exp, n);
    }

    public Int or(int n) {
        return value(new Int(fmt("(%s|%s)", exp, n)));
    }

    public void orAssign(int n) {
        emit("%s|=%s;", exp, n);
    }

    public Int xor(int n) {
        return value(new Int(fmt("(%s^%s)", exp, n)));
    }

    public void xorAssign(int n) {
        emit("%s^=%s;", exp, n);
    }

    public Int leftShift(int n) {
        return value(new Int(fmt("(%s<<%s)", exp, n)));
    }

    public void leftShiftAssign(int n) {
        emit("%s<<=%s;", exp, n);
    }

    public Int rightShift(int n) {
        return value(new Int(fmt("(%s>>%s)", exp, n)));
    }

    public void rightShiftAssign(int n) {
        emit("%s>>=%s;", exp, n);
    }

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
