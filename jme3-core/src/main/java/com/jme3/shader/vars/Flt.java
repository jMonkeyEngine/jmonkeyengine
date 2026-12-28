package com.jme3.shader.vars;

public class Flt extends Num<Flt, Float> {

    public static final String TYPE = "float";

    public Flt(String exp) {
        super(TYPE, exp);
    }

    public Flt(float f) {
        this(Float.toString(f));
        materialize();
    }

    @Override
    public Flt create(String exp) {
        return new Flt(exp);
    }

    public Int Int() {
        return value(new Int(fmt("int(%s)", exp)));
    }

    public Flt add(Int i) {
        return value(new Flt(fmt("(%s+%s)", exp, i)));
    }

    public Flt sub(Int i) {
        return value(new Flt(fmt("(%s-%s)", exp, i)));
    }

    public Flt mult(Int i) {
        return value(new Flt(fmt("(%s*%s)", exp, i)));
    }

    public Flt div(Int i) {
        return value(new Flt(fmt("(%s/%s)", exp, i)));
    }

    public Flt addLocal(Int i) {
        emit("%s+=%s;", exp, i);
        return this;
    }

    public Flt subLocal(Int i) {
        emit("%s-=%s;", exp, i);
        return this;
    }

    public Flt multLocal(Int i) {
        emit("%s*=%s;", exp, i);
        return this;
    }

    public Flt divLocal(Int i) {
        emit("%s/=%s;", exp, i);
        return this;
    }

    public Flt rem(Flt f) {
        return value(new Flt(fmt("mod(%s,%s)", exp, f)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Flt plus(Int v) {
        return add(v);
    }

    public Flt minus(Int v) {
        return sub(v);
    }

    public Flt times(Int v) {
        return mult(v);
    }

    public Flt multiply(Int v) {
        return mult(v);
    }

    public void plusAssign(Int v) {
        addLocal(v);
    }

    public void minusAssign(Int v) {
        subLocal(v);
    }

    public void timesAssign(Int v) {
        multLocal(v);
    }

    public void multiplyAssign(Int v) {
        multLocal(v);
    }

    public void divAssign(Int v) {
        divLocal(v);
    }

    public Flt mod(Flt n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    public Flt remainder(Flt n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    public void remAssign(Flt n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    public void remainderAssign(Flt n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    public Flt power(Flt n) {
        return value(new Flt(fmt("pow(%s,%s)", exp, n)));
    }

    public void powerAssign(Flt n) {
        emit("%s=pow(%s,%s);", exp, exp, n);
    }

    public Flt rem(Float n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    public Flt mod(Float n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    public Flt remainder(Float n) {
        return value(new Flt(fmt("mod(%s,%s)", exp, n)));
    }

    public void remAssign(Float n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    public void remainderAssign(Float n) {
        emit("%s=mod(%s,%s);", exp, exp, n);
    }

    public Flt power(Float n) {
        return value(new Flt(fmt("pow(%s,%s)", exp, n)));
    }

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
