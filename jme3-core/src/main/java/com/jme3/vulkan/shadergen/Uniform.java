package com.jme3.vulkan.shadergen;

import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.descriptors.DescriptorType;
import com.jme3.vulkan.shadergen.struct.StructVar;

public class Uniform <T extends StructVar> extends DescriptorGlobal<T> {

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
     * @see DescriptorGlobal#DescriptorGlobal(DescriptorType, int, DescriptorGlobal, int, Var)
     */
    public Uniform(DescriptorGlobal<T> original, int set, T value) {
        super(DescriptorType.UniformBuffer, 1, original, set, value);
    }


    @Override
    protected void compile(ShaderLogic logic, T value, T ref) {
        logic.add("layout(%s,set=%d,binding=%s) uniform %s_t{", getValue().getLayout().getIdentifier(),
                getSet(), bindingReference(logic), logic.generateUniqueName());
        for (StructVar.Member f : value.getFields(StructVar.Member.class)) {
            logic.add("%s %s;", f.getType(), f.getName());
        }
        logic.add("}%s;", ref);
    }

    public StructLayout getLayout() {
        return getValue().getLayout();
    }

}
