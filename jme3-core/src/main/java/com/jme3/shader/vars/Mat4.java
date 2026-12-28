package com.jme3.shader.vars;

public final class Mat4 extends MathVar<Mat4> {

    public static final String TYPE = "mat4";

    /**
     * Constructs a zero matrix.
     */
    public Mat4() {
        this("mat4(0.0)");
        materialize();
    }

    public Mat4(float diagonal) {
        this(fmt("mat4(%f)", diagonal));
        materialize();
    }

    public Mat4(Flt diagonal) {
        this(fmt("mat4(%s)", diagonal));
        materialize();
    }

    public Mat4(Vec4 col0, Vec4 col1, Vec4 col2, Vec4 col3) {
        this(fmt("mat4(%s,%s,%s,%s)", col0, col1, col2, col3));
        materialize();
    }

    public Mat4(Mat4 m) {
        this(fmt("mat4(%s)", m));
        materialize();
    }

    /**
     * Expands {@code m} into a 4x4 matrix, with the new row and column set to the
     * identity matrix's (0,0,0,1).
     */
    public Mat4(Mat3 m) {
        this(fmt("mat4(%s)", m));
        materialize();
    }

    public Mat4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Mat4 create(String exp) {
        return new Mat4(exp);
    }

    public Vec4 mult(Vec4 v) {
        return value(new Vec4(fmt("(%s*%s)", exp, v)));
    }

    public Mat4 mult(Flt f) {
        return value(new Mat4(fmt("(%s*%s)", exp, f)));
    }

    /**
     * Gets column {@code i} (0-3) of this matrix.
     */
    public Vec4 col(int i) {
        return new Vec4(fmt("%s[%d]", exp, i));
    }

    public Mat4 transpose() {
        return value(create(fmt("transpose(%s)", exp)));
    }

    public Mat4 inverse() {
        return value(create(fmt("inverse(%s)", exp)));
    }

    public Flt determinant() {
        return value(new Flt(fmt("determinant(%s)", exp)));
    }

    /**
     * Gets the upper-left 3x3 submatrix of this matrix.
     */
    public Mat3 mat3() {
        return value(new Mat3(fmt("mat3(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Vec4 times(Vec4 v) {
        return mult(v);
    }

    public Vec4 multiply(Vec4 v) {
        return mult(v);
    }

    public Mat4 times(Flt s) {
        return mult(s);
    }

    public Mat4 multiply(Flt s) {
        return mult(s);
    }

    public Mat4 div(Flt s) {
        return value(new Mat4(fmt("(%s/%s)", exp, s)));
    }

    public void timesAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(Flt s) {
        emit("%s/=%s;", exp, s);
    }

    public Mat4 times(float s) {
        return value(new Mat4(fmt("(%s*%s)", exp, s)));
    }

    public Mat4 multiply(float s) {
        return times(s);
    }

    public Mat4 div(float s) {
        return value(new Mat4(fmt("(%s/%s)", exp, s)));
    }

    public void timesAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    public void multiplyAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    public void divAssign(float s) {
        emit("%s/=%s;", exp, s);
    }

    public Vec4 get(int i) {
        return new Vec4(fmt("%s[%s]", exp, i));
    }

    public Vec4 getAt(int i) {
        return get(i);
    }

    public void set(int i, Vec4 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    public void putAt(int i, Vec4 column) {
        set(i, column);
    }

    public Vec4 get(Int i) {
        return new Vec4(fmt("%s[%s]", exp, i));
    }

    public Vec4 getAt(Int i) {
        return get(i);
    }

    public void set(Int i, Vec4 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    public void putAt(Int i, Vec4 column) {
        set(i, column);
    }

}
