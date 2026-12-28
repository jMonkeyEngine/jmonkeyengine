package com.jme3.shader.vars;

public class UInt extends Num<UInt, Integer> {

    public static final String TYPE = "uint";

    public UInt(String exp) {
        super(TYPE, exp);
    }

    public UInt(int i) {
        this(Integer.toUnsignedString(i) + "u");
        materialize();
    }

    public UInt(UInt i) {
        this(i.toString());
        materialize();
    }

    @Override
    public UInt create(String exp) {
        return new UInt(exp);
    }

    public Flt flt() {
        return value(new Flt(fmt("float(%s)", exp)));
    }

    public Int Int() {
        return value(new Int(fmt("int(%s)", exp)));
    }

    public UInt shiftLeft(int n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    public UInt shiftLeft(UInt n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    public UInt shiftRight(int n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
    }

    public UInt shiftRight(UInt n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
    }

    public void shiftLeftLocal(int n) {
        emit("%s<<=%s;", exp, n);
    }

    public void shiftLeftLocal(UInt n) {
        emit("%s<<=%s;", exp, n);
    }

    public void shiftRightLocal(int n) {
        emit("%s>>=%s;", exp, n);
    }

    public void shiftRightLocal(UInt n) {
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

    public UInt rem(UInt n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    public UInt remainder(UInt n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    public UInt mod(UInt n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    public void remAssign(UInt n) {
        emit("%s%%=%s;", exp, n);
    }

    public void remainderAssign(UInt n) {
        emit("%s%%=%s;", exp, n);
    }

    public UInt and(UInt n) {
        return value(new UInt(fmt("(%s&%s)", exp, n)));
    }

    public void andAssign(UInt n) {
        emit("%s&=%s;", exp, n);
    }

    public UInt or(UInt n) {
        return value(new UInt(fmt("(%s|%s)", exp, n)));
    }

    public void orAssign(UInt n) {
        emit("%s|=%s;", exp, n);
    }

    public UInt xor(UInt n) {
        return value(new UInt(fmt("(%s^%s)", exp, n)));
    }

    public void xorAssign(UInt n) {
        emit("%s^=%s;", exp, n);
    }

    public UInt leftShift(UInt n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    public void leftShiftAssign(UInt n) {
        emit("%s<<=%s;", exp, n);
    }

    public UInt rightShift(UInt n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
    }

    public void rightShiftAssign(UInt n) {
        emit("%s>>=%s;", exp, n);
    }

    public UInt rem(int n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    public UInt remainder(int n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    public UInt mod(int n) {
        return value(new UInt(fmt("(%s%%%s)", exp, n)));
    }

    public void remAssign(int n) {
        emit("%s%%=%s;", exp, n);
    }

    public void remainderAssign(int n) {
        emit("%s%%=%s;", exp, n);
    }

    public UInt and(int n) {
        return value(new UInt(fmt("(%s&%s)", exp, n)));
    }

    public void andAssign(int n) {
        emit("%s&=%s;", exp, n);
    }

    public UInt or(int n) {
        return value(new UInt(fmt("(%s|%s)", exp, n)));
    }

    public void orAssign(int n) {
        emit("%s|=%s;", exp, n);
    }

    public UInt xor(int n) {
        return value(new UInt(fmt("(%s^%s)", exp, n)));
    }

    public void xorAssign(int n) {
        emit("%s^=%s;", exp, n);
    }

    public UInt leftShift(int n) {
        return value(new UInt(fmt("(%s<<%s)", exp, n)));
    }

    public void leftShiftAssign(int n) {
        emit("%s<<=%s;", exp, n);
    }

    public UInt rightShift(int n) {
        return value(new UInt(fmt("(%s>>%s)", exp, n)));
    }

    public void rightShiftAssign(int n) {
        emit("%s>>=%s;", exp, n);
    }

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
