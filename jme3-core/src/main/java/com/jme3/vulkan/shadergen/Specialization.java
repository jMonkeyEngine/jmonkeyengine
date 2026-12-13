package com.jme3.vulkan.shadergen;

import com.jme3.vulkan.shadergen.vars.Var;

/**
 * A specialization constant: a constant whose value can be given when a pipeline is created, without
 * recompiling the shader. It occupies no descriptor binding.
 * <p>
 * A technique sets each constant's value before creating a pipeline, then puts
 * {@link Shader#getSpecializationConstants()} into the
 * {@link com.jme3.vulkan.material.experimental.PipelineKey#setSpecialization pipeline key}. A
 * constant may be a {@code bool}, {@code int}, {@code uint} or {@code float}, given as a
 * {@link Boolean}, {@link Integer}, {@link Integer} or {@link Float} respectively.
 *
 * @param <T> type of the constant
 */
public class Specialization <T extends Var> extends BlockGlobal<ConstantId, T> {

    /**
     * @param id constant id the value is specialized by
     * @param value default value of the constant
     * @throws IllegalArgumentException if {@code value}'s type can't be a specialization constant
     */
    public Specialization(int id, T value) {
        super(new ConstantId(id), value);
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
        logic.add("layout(constant_id=%d) const %s %s=%s;", getKey().getId(), value.getType(), ref, value);
    }

    /**
     * Assigns the value this constant is specialized to in pipelines created after this call.
     *
     * @see Shader#setSpecializationValue(Specialization, Object)
     */
    public void set(Object value) {
        getShader().setSpecializationValue(this, value);
    }

}
