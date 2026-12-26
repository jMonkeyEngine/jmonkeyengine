package com.jme3.vulkan.shadergen;

import com.jme3.vulkan.descriptors.DescriptorType;
import com.jme3.vulkan.shadergen.vars.Var;

/**
 * A combined image sampler descriptor.
 *
 * @param <T> sampler type
 */
public class Sampler <T extends Var> extends DescriptorGlobal<T> {

    /**
     * @param set descriptor set the sampler is bound in
     * @param binding binding within the set, or {@link #AUTO_BINDING} to have one assigned
     * @param value sampler type
     */
    public Sampler(int set, int binding, T value) {
        super(DescriptorType.CombinedImageSampler, 1, set, binding, value);
    }

    /**
     * Creates a sampler replacing {@code original} in shaders declaring both.
     *
     * @see DescriptorGlobal#DescriptorGlobal(DescriptorType, int, DescriptorGlobal, int, Object)
     */
    public Sampler(DescriptorGlobal<T> original, int set, T value) {
        super(DescriptorType.CombinedImageSampler, 1, original, set, value);
    }


    @Override
    protected void compile(ShaderLogic logic, T value, T ref) {
        logic.add("layout(set=%d,binding=%s) uniform %s %s;", getSet(), bindingReference(logic), value.getType(), ref);
    }

}
