package com.jme3.vulkan.shadergen;

import com.jme3.vulkan.descriptors.DescriptorType;
import com.jme3.vulkan.shadergen.struct.StructVar;

public class Storage <T extends StructVar> extends DescriptorGlobal<T> {

    private final boolean writable;

    /**
     * Creates a read-only storage buffer.
     *
     * @param set descriptor set the storage buffer is bound in
     * @param binding binding within the set, or {@link #AUTO_BINDING} to have one assigned
     * @param value struct of the buffer's contents
     */
    public Storage(int set, int binding, T value) {
        this(set, binding, value, false);
    }

    /**
     * @param writable true if shaders write to the buffer; a read-only buffer is declared
     *                 {@code readonly}, which vertex, tessellation and geometry shaders need unless
     *                 the {@code vertexPipelineStoresAndAtomics} feature is enabled
     */
    public Storage(int set, int binding, T value, boolean writable) {
        super(DescriptorType.StorageBuffer, 1, set, binding, value);
        this.writable = writable;
    }

    /**
     * Creates a storage buffer replacing {@code original} in shaders declaring both.
     *
     * @param writable true if shaders write to the buffer
     * @see DescriptorGlobal#DescriptorGlobal(DescriptorType, int, DescriptorGlobal, int, Var)
     */
    public Storage(DescriptorGlobal<T> original, int set, T value, boolean writable) {
        super(DescriptorType.StorageBuffer, 1, original, set, value);
        this.writable = writable;
    }


    public boolean isWritable() {
        return writable;
    }

    @Override
    protected void compile(ShaderLogic logic, T value, T ref) {
        logic.add("layout(%s,set=%d,binding=%s) %sbuffer %s_t{", getValue().getLayout().getIdentifier(),
                getSet(), bindingReference(logic), writable ? "" : "readonly ", logic.generateUniqueName());
        for (StructVar.Member f : value.getFields(StructVar.Member.class)) {
            logic.add("%s %s;", f.getType(), f.getName());
        }
        logic.add("}%s;", ref);
    }

}
