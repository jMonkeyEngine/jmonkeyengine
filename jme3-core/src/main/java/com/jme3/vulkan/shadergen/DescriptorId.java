package com.jme3.vulkan.shadergen;

/**
 * Key of a {@link DescriptorGlobal}. Keys are compared by identity: each new descriptor global has
 * its own, and a descriptor global overriding another shares the original's, which is how it
 * hides the original within a shader.
 *
 * <p>The key carries no set or binding. The set is chosen by the global that ends up in the
 * shader, and the binding is assigned by the shader when it is compiled; see
 * {@link Shader#getBinding(DescriptorGlobal)}.</p>
 */
public final class DescriptorId {

    DescriptorId() {}

    @Override
    public String toString() {
        return "DescriptorId@" + Integer.toHexString(System.identityHashCode(this));
    }

}
