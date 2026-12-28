package com.jme3.shader.vars;

import com.jme3.shader.ShaderLogic;

/**
 * A GLSL value, named by an expression.
 *
 * <p>While the body of a shader function is generated, the result of every operation, such as
 * {@code a.add(b)} or {@code new Vec3(x, y, z)}, is stored in a new variable as soon as it is
 * made, so it is computed once, where the operation is made, from the values its operands have
 * then. Vars naming something that already exists, such as parameters, globals, struct members,
 * swizzles and array elements, name it directly instead, so writing them writes what they name.
 * Vars made from a raw expression with a {@code (String)} constructor are also written as given,
 * wherever they are used. See {@link ShaderLogic#isEager()}.</p>
 *
 * @param <SELF> type of the var itself, returned by operations
 */
public abstract class AbstractVar <SELF extends AbstractVar> implements Var {

    /** GLSL type of the value. */
    protected final String type;
    /** GLSL expression naming the value. */
    protected String exp;

    /**
     * Creates a var.
     *
     * @param type GLSL type
     * @param exp GLSL expression naming the value
     */
    public AbstractVar(String type, String exp) {
        this.type = type;
        this.exp = exp;
    }

    @Override
    public String toString() {
        return exp;
    }

    /**
     * Declares a new variable holding this expression. This var is left as it was, so a var
     * naming something else, such as a struct member, keeps naming it.
     *
     * @return the new variable
     */
    @Override
    public SELF declare() {
        return declare(logic().generateUniqueName());
    }

    /**
     * Copies this value into a new variable, e.g. to keep the value of a struct member before
     * writing the member. Results of operations are variables of their own already, so need
     * not be copied.
     *
     * @return the new variable
     */
    public SELF copy() {
        return declare();
    }

    @Override @SuppressWarnings("unchecked")
    public SELF declare(String variableName) {
        emit("%s %s=%s;", type, variableName, exp);
        return (SELF)create(variableName);
    }

    /**
     * Points this var at another expression, e.g. when the struct holding it as a member is
     * pointed elsewhere.
     *
     * @param exp new expression
     */
    public void setExpression(String exp) {
        this.exp = exp;
    }

    @Override
    public String getType() {
        return type;
    }

    /**
     * Emits {@code this=v.this;}.
     *
     * @param v operand
     */
    public void set(SELF v) {
        emit(fmt("%s=%s;", exp, v.exp));
    }

    /**
     * Stores {@code var}, the result of an operation, in a new variable if the body of a function
     * is being generated.
     *
     * @param var result
     * @param <T> type of the result
     * @return the new variable, or {@code var} itself
     */
    protected static <T extends Var> T value(T var) {
        ShaderLogic logic = ShaderLogic.get();
        return logic != null ? logic.value(var) : var;
    }

    /**
     * Stores this var's expression in a new variable, which this var then names, if the body of
     * a function is being generated. Called by the constructors making a value from components,
     * e.g. {@code new Vec3(x, y, z)}, but not by those taking an expression.
     */
    protected final void materialize() {
        ShaderLogic logic = ShaderLogic.get();
        if (logic != null && logic.isEager()) {
            String name = logic.generateUniqueName();
            logic.add(fmt("%s %s=%s;", type, name, exp));
            exp = name;
        }
    }

    /**
     * Adds formatted code to the function being generated.
     *
     * @param code format of the code
     * @param args arguments of the format
     * @throws IllegalStateException if no stage is being generated
     */
    protected void emit(String code, Object... args) {
        logic().add(fmt(code, args));
    }

    /**
     * Adds code to the function being generated.
     *
     * @param code code to add
     * @throws IllegalStateException if no stage is being generated
     */
    protected void emit(String code) {
        logic().add(code);
    }

    /**
     * Gets the generator of the stage being generated, looked up when needed rather than when
     * this var is made, since a var may be made outside of generation, e.g. as a member of a
     * struct describing a buffer.
     *
     * @return current generator
     * @throws IllegalStateException if no stage is being generated
     */
    protected static ShaderLogic logic() {
        ShaderLogic logic = ShaderLogic.get();
        if (logic == null) {
            throw new IllegalStateException("No shader stage is being generated.");
        }
        return logic;
    }

    /**
     * Formats a string with the root locale, so GLSL literals use a period.
     *
     * @param format format string
     * @param args arguments
     * @return formatted string
     */
    protected static String fmt(String format, Object... args) {
        // GLSL literals use a period, whatever the default locale
        return String.format(java.util.Locale.ROOT, format, args);
    }

}
