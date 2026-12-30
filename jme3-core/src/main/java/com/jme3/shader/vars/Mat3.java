package com.jme3.shader.vars;

/**
 * GLSL {@code mat3} var.
 */
public final class Mat3 extends MathVar<Mat3> {

    /** GLSL name of the type. */
    public static final String TYPE = "mat3";

    /**
     * Constructs a zero matrix.
     */
    public Mat3() {
        this("mat3(0.0)");
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat3(diagonal)}.
     *
     * @param diagonal value of the diagonal
     */
    public Mat3(float diagonal) {
        this(fmt("mat3(%f)", diagonal));
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat3(diagonal)}.
     *
     * @param diagonal value of the diagonal
     */
    public Mat3(Flt diagonal) {
        this(fmt("mat3(%s)", diagonal));
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat3(col0,col1,col2)}.
     *
     * @param col0 operand
     * @param col1 operand
     * @param col2 operand
     */
    public Mat3(Vec3 col0, Vec3 col1, Vec3 col2) {
        this(fmt("mat3(%s,%s,%s)", col0, col1, col2));
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat3(m)}.
     *
     * @param m matrix operand
     */
    public Mat3(Mat3 m) {
        this(fmt("mat3(%s)", m));
        materialize();
    }

    /**
     * Constructs the upper-left 3x3 submatrix of {@code m}.
     *
     * @param m 4x4 matrix
     */
    public Mat3(Mat4 m) {
        this(fmt("mat3(%s)", m));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Mat3(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Mat3 create(String exp) {
        return new Mat3(exp);
    }

    /**
     * Returns {@code (this*v)}.
     *
     * @param v operand
     * @return result
     */
    public Vec3 mult(Vec3 v) {
        return value(new Vec3(fmt("(%s*%s)", exp, v)));
    }

    /**
     * Gets column {@code i} (0-2) of this matrix.
     *
     * @param i column index
     * @return var naming the column
     */
    public Vec3 col(int i) {
        return new Vec3(fmt("%s[%d]", exp, i));
    }

    /**
     * Returns {@code transpose(this)}.
     *
     * @return result
     */
    public Mat3 transpose() {
        return value(create(fmt("transpose(%s)", exp)));
    }

    /**
     * Returns {@code inverse(this)}.
     *
     * @return result
     */
    public Mat3 inverse() {
        return value(create(fmt("inverse(%s)", exp)));
    }

    /**
     * Returns {@code determinant(this)}.
     *
     * @return result
     */
    public Flt determinant() {
        return value(new Flt(fmt("determinant(%s)", exp)));
    }

    /**
     * Expands this matrix into a 4x4 matrix, with the new row and column set to the
     * identity matrix's (0,0,0,1).
     *
     * @return 4x4 matrix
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

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Vec3 times(Vec3 v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Vec3 multiply(Vec3 v) {
        return mult(v);
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat3 times(Flt s) {
        return value(new Mat3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #times}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat3 multiply(Flt s) {
        return times(s);
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat3 div(Flt s) {
        return value(new Mat3(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(Flt s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(Flt s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code (this*s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat3 times(float s) {
        return value(new Mat3(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #times}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat3 multiply(float s) {
        return times(s);
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat3 div(float s) {
        return value(new Mat3(fmt("(%s/%s)", exp, s)));
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void timesAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this*=s;}.
     *
     * @param s scalar operand
     */
    public void multiplyAssign(float s) {
        emit("%s*=%s;", exp, s);
    }

    /**
     * Emits {@code this/=s;}.
     *
     * @param s scalar operand
     */
    public void divAssign(float s) {
        emit("%s/=%s;", exp, s);
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public Vec3 get(int i) {
        return new Vec3(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Vec3 getAt(int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=column;}.
     *
     * @param i index
     * @param column operand
     */
    public void set(int i, Vec3 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param column operand
     */
    public void putAt(int i, Vec3 column) {
        set(i, column);
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public Vec3 get(Int i) {
        return new Vec3(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Vec3 getAt(Int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=column;}.
     *
     * @param i index
     * @param column operand
     */
    public void set(Int i, Vec3 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param column operand
     */
    public void putAt(Int i, Vec3 column) {
        set(i, column);
    }

}
