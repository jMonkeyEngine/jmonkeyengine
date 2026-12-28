package com.jme3.shader.vars;

public final class Mat3 extends MathVar<Mat3> {

    public static final String TYPE = "mat3";

    /**
     * Constructs a zero matrix.
     */
    public Mat3() {
        this("mat3(0.0)");
        materialize();
    }

    public Mat3(float diagonal) {
        this(fmt("mat3(%f)", diagonal));
        materialize();
    }

    public Mat3(Flt diagonal) {
        this(fmt("mat3(%s)", diagonal));
        materialize();
    }

    public Mat3(Vec3 col0, Vec3 col1, Vec3 col2) {
        this(fmt("mat3(%s,%s,%s)", col0, col1, col2));
        materialize();
    }

    public Mat3(Mat3 m) {
        this(fmt("mat3(%s)", m));
        materialize();
    }

    /**
     * Constructs the upper-left 3x3 submatrix of {@code m}.
     */
    public Mat3(Mat4 m) {
        this(fmt("mat3(%s)", m));
        materialize();
    }

    public Mat3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Mat3 create(String exp) {
        return new Mat3(exp);
    }

    public Vec3 mult(Vec3 v) {
        return value(new Vec3(fmt("(%s*%s)", exp, v)));
    }

    /**
     * Gets column {@code i} (0-2) of this matrix.
     */
    public Vec3 col(int i) {
        return new Vec3(fmt("%s[%d]", exp, i));
    }

    public Mat3 transpose() {
        return value(create(fmt("transpose(%s)", exp)));
    }

    public Mat3 inverse() {
        return value(create(fmt("inverse(%s)", exp)));
    }

    public Flt determinant() {
        return value(new Flt(fmt("determinant(%s)", exp)));
    }

    /**
     * Expands this matrix into a 4x4 matrix, with the new row and column set to the
     * identity matrix's (0,0,0,1).
     */
    public Mat4 mat4() {
        return value(new Mat4(fmt("mat4(%s)", exp)));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    public Vec3 times(Vec3 v) {
        return mult(v);
    }

    public Vec3 multiply(Vec3 v) {
        return mult(v);
    }

    public Mat3 times(Flt s) {
        return value(new Mat3(fmt("(%s*%s)", exp, s)));
    }

    public Mat3 multiply(Flt s) {
        return times(s);
    }

    public Mat3 div(Flt s) {
        return value(new Mat3(fmt("(%s/%s)", exp, s)));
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

    public Mat3 times(float s) {
        return value(new Mat3(fmt("(%s*%s)", exp, s)));
    }

    public Mat3 multiply(float s) {
        return times(s);
    }

    public Mat3 div(float s) {
        return value(new Mat3(fmt("(%s/%s)", exp, s)));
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

    public Vec3 get(int i) {
        return new Vec3(fmt("%s[%s]", exp, i));
    }

    public Vec3 getAt(int i) {
        return get(i);
    }

    public void set(int i, Vec3 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    public void putAt(int i, Vec3 column) {
        set(i, column);
    }

    public Vec3 get(Int i) {
        return new Vec3(fmt("%s[%s]", exp, i));
    }

    public Vec3 getAt(Int i) {
        return get(i);
    }

    public void set(Int i, Vec3 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    public void putAt(Int i, Vec3 column) {
        set(i, column);
    }

}
