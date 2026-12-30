package com.jme3.shader;

import com.jme3.util.struct.ShadeableStruct;
import com.jme3.descriptors.DescriptorType;
import com.jme3.shader.struct.ShaderStructs;

/**
 * Uniform buffer global, declared as a GLSL {@code uniform} block whose contents are described by a
 * struct.
 *
 * @param <T> type of the struct
 */
public class Uniform <T extends ShadeableStruct> extends DescriptorGlobal<T> {

    /**
     * Creates a uniform buffer.
     *
     * @param set descriptor set the uniform buffer is bound in
     * @param binding binding within the set, or {@link #AUTO_BINDING} to have one assigned
     * @param value struct of the buffer's contents
     */
    public Uniform(int set, int binding, T value) {
        super(DescriptorType.UniformBuffer, 1, set, binding, value);
    }

    /**
     * Creates a uniform buffer replacing {@code original} in shaders declaring both.
     *
     * @param original global to replace
     * @param set descriptor set number
     * @param value struct describing the buffer contents
     * @see DescriptorGlobal#DescriptorGlobal(DescriptorType, int, DescriptorGlobal, int, Object)
     */
    public Uniform(DescriptorGlobal<T> original, int set, T value) {
        super(DescriptorType.UniformBuffer, 1, original, set, value);
    }


    @Override
    protected T createReference(T value, String name) {
        return ShaderStructs.reference(value, name);
    }

    @Override
    protected void compile(ShaderLogic logic, T value, T ref) {
        logic.add("layout(%s,set=%d,binding=%s) uniform %s_t{", ShaderStructs.getBlockLayout(value),
                getSet(), bindingReference(logic), logic.generateUniqueName());
        ShaderStructs.declareMembers(logic, value);
        logic.add("}%s;", ShaderStructs.expression(ref));
    }

    /**
     * Returns the layout of the buffer contents.
     *
     * @return GLSL layout of the buffer's contents
     */
    public String getLayout() {
        return getValue().getLayout();
    }

}
