package com.jme3.shader;

import com.jme3.material.PipelineKey;
import com.jme3.shader.vars.Var;

/**
 * A specialization constant: a constant whose value can be given when a pipeline is created, without
 * recompiling the shader. It occupies no descriptor binding.
 * <p>
 * A technique sets each constant's value before creating a pipeline, then puts
 * {@link Shader#getSpecializationConstants()} into the
 * {@link PipelineKey#setSpecialization pipeline key}. A
 * constant may be a {@code bool}, {@code int}, {@code uint} or {@code float}, given as a
 * {@link Boolean}, {@link Integer}, {@link Integer} or {@link Float} respectively.
 * <p>
 * Constants are not given ids by hand: the shader numbers the constants it uses when it is
 * compiled, so constants declared by different libraries never collide. A constant can replace
 * another within a shader by being {@link Global#specialization(Specialization, Var) created from}
 * it, taking over the original's {@link ConstantId key}.
 *
 * @param <T> type of the constant
 */
public class Specialization <T extends Var> extends BlockGlobal<ConstantId, T> {

    /**
     * Creates a new constant.
     *
     * @param value default value of the constant
     * @throws IllegalArgumentException if {@code value}'s type can't be a specialization constant
     */
    public Specialization(T value) {
        this(new ConstantId(), value);
    }

    /**
     * Creates a constant that replaces {@code original} in any shader that declares both, such
     * as a shader overriding a constant of a library it imports. Code that uses the original,
     * including the library's own code, then reads this constant instead.
     *
     * @param original constant to replace
     * @param value default value of the constant
     * @throws IllegalArgumentException if {@code value}'s type differs from the original's, or
     *                                  can't be a specialization constant
     */
    public Specialization(Specialization<?> original, T value) {
        this(original.getKey(), value);
        if (!value.getType().equals(original.getValue().getType())) {
            throw new IllegalArgumentException("Constant of type " + value.getType()
                    + " cannot override a constant of type " + original.getValue().getType() + ".");
        }
    }

    private Specialization(ConstantId key, T value) {
        super(key, value);
        switch (value.getType()) {
            case "bool":
            case "int":
            case "uint":
            case "float":
                break;
            default:
                throw new IllegalArgumentException("Type " + value.getType() + " cannot be a specialization constant.");
        }
    }

    @Override
    protected void compile(ShaderLogic logic, T value, T ref) {
        // numbered by the shader being generated, the same in each of its stages
        int id = logic.getSource().assignSpecializationId(getKey());
        logic.add("layout(constant_id=%d) const %s %s=%s;", id, value.getType(), ref, value);
    }

    /**
     * Assigns the value this constant is specialized to in pipelines created after this call.
     *
     * @param value value to specialize to
     * @see Shader#setSpecializationValue(Specialization, Object)
     */
    public void set(Object value) {
        getShader().setSpecializationValue(this, value);
    }

}
