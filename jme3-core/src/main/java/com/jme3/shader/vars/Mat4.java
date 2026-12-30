package com.jme3.shader.vars;

/**
 * GLSL {@code mat4} var.
 */
public final class Mat4 extends MathVar<Mat4> {

    /** GLSL name of the type. */
    public static final String TYPE = "mat4";

    /**
     * Constructs a zero matrix.
     */
    public Mat4() {
        this("mat4(0.0)");
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat4(diagonal)}.
     *
     * @param diagonal value of the diagonal
     */
    public Mat4(float diagonal) {
        this(fmt("mat4(%f)", diagonal));
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat4(diagonal)}.
     *
     * @param diagonal value of the diagonal
     */
    public Mat4(Flt diagonal) {
        this(fmt("mat4(%s)", diagonal));
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat4(col0,col1,col2,col3)}.
     *
     * @param col0 operand
     * @param col1 operand
     * @param col2 operand
     * @param col3 operand
     */
    public Mat4(Vec4 col0, Vec4 col1, Vec4 col2, Vec4 col3) {
        this(fmt("mat4(%s,%s,%s,%s)", col0, col1, col2, col3));
        materialize();
    }

    /**
     * Creates a new variable holding {@code mat4(m)}.
     *
     * @param m matrix operand
     */
    public Mat4(Mat4 m) {
        this(fmt("mat4(%s)", m));
        materialize();
    }

    /**
     * Expands {@code m} into a 4x4 matrix, with the new row and column set to the
     * identity matrix's (0,0,0,1).
     *
     * @param m 3x3 matrix
     */
    public Mat4(Mat3 m) {
        this(fmt("mat4(%s)", m));
        materialize();
    }

    /**
     * Creates a var naming a GLSL expression, which is written as given wherever the var is used.
     *
     * @param exp GLSL expression
     */
    public Mat4(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Mat4 create(String exp) {
        return new Mat4(exp);
    }

    /**
     * Returns {@code (this*v)}.
     *
     * @param v operand
     * @return result
     */
    public Vec4 mult(Vec4 v) {
        return value(new Vec4(fmt("(%s*%s)", exp, v)));
    }

    /**
     * Returns {@code (this*f)}.
     *
     * @param f operand
     * @return result
     */
    public Mat4 mult(Flt f) {
        return value(new Mat4(fmt("(%s*%s)", exp, f)));
    }

    /**
     * Gets column {@code i} (0-3) of this matrix.
     *
     * @param i column index
     * @return var naming the column
     */
    public Vec4 col(int i) {
        return new Vec4(fmt("%s[%d]", exp, i));
    }

    /**
     * Returns {@code transpose(this)}.
     *
     * @return result
     */
    public Mat4 transpose() {
        return value(create(fmt("transpose(%s)", exp)));
    }

    /**
     * Returns {@code inverse(this)}.
     *
     * @return result
     */
    public Mat4 inverse() {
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
     * Gets the upper-left 3x3 submatrix of this matrix.
     *
     * @return 3x3 matrix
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

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Vec4 times(Vec4 v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param v operand
     * @return result
     */
    public Vec4 multiply(Vec4 v) {
        return mult(v);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat4 times(Flt s) {
        return mult(s);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #mult}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat4 multiply(Flt s) {
        return mult(s);
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat4 div(Flt s) {
        return value(new Mat4(fmt("(%s/%s)", exp, s)));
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
    public Mat4 times(float s) {
        return value(new Mat4(fmt("(%s*%s)", exp, s)));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #times}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat4 multiply(float s) {
        return times(s);
    }

    /**
     * Returns {@code (this/s)}.
     *
     * @param s scalar operand
     * @return result
     */
    public Mat4 div(float s) {
        return value(new Mat4(fmt("(%s/%s)", exp, s)));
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
    public Vec4 get(int i) {
        return new Vec4(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Vec4 getAt(int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=column;}.
     *
     * @param i index
     * @param column operand
     */
    public void set(int i, Vec4 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param column operand
     */
    public void putAt(int i, Vec4 column) {
        set(i, column);
    }

    /**
     * Returns {@code this[i]}, which names it directly, so writing it writes this var.
     *
     * @param i index
     * @return var naming the element
     */
    public Vec4 get(Int i) {
        return new Vec4(fmt("%s[%s]", exp, i));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #get}.
     *
     * @param i index
     * @return result
     */
    public Vec4 getAt(Int i) {
        return get(i);
    }

    /**
     * Emits {@code this[i]=column;}.
     *
     * @param i index
     * @param column operand
     */
    public void set(Int i, Vec4 column) {
        emit("%s[%s]=%s;", exp, i, column);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param column operand
     */
    public void putAt(Int i, Vec4 column) {
        set(i, column);
    }

}
