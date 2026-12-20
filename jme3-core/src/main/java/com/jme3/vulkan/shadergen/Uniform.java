package com.jme3.vulkan.shadergen;

import com.jme3.util.struct.ShadeableStruct;
import com.jme3.vulkan.descriptors.DescriptorType;
import com.jme3.vulkan.shadergen.struct.ShaderStructs;

public class Uniform <T extends ShadeableStruct> extends DescriptorGlobal<T> {

    /**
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
     * @return GLSL layout of the buffer's contents
     */
    public String getLayout() {
        return getValue().getLayout();
    }

}
