package com.jme3.vulkan.shadergen.vars;

import com.jme3.vulkan.shadergen.ShaderLogic;

public abstract class AbstractVar <SELF extends AbstractVar> implements Var {

    protected final String type;
    protected String exp;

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

    public void set(SELF v) {
        emit(fmt("%s=%s;", exp, v.exp));
    }

    protected void emit(String code, Object... args) {
        logic().add(fmt(code, args));
    }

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

    protected static String fmt(String format, Object... args) {
        // GLSL literals use a period, whatever the default locale
        return String.format(java.util.Locale.ROOT, format, args);
    }

}
