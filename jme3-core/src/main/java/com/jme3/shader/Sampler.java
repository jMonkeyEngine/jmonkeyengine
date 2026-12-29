package com.jme3.shader;

import com.jme3.descriptors.DescriptorType;
import com.jme3.shader.vars.Var;

/**
 * A combined image sampler descriptor.
 *
 * @param <T> sampler type
 */
public class Sampler <T extends Var> extends DescriptorGlobal<T> {

    /**
     * Creates a combined image sampler.
     *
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
     * @param original global to replace
     * @param set descriptor set number
     * @param value var of the sampler type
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
