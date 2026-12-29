package com.jme3.opengl;

import com.jme3.descriptors.AbstractDescriptorSet;
import com.jme3.descriptors.BindingLogic;
import com.jme3.descriptors.DescriptorSetLayout;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Descriptor set of an OpenGL engine. OpenGL has no descriptor sets, so the set keeps what each
 * descriptor was last updated to, both the bound value and the artifact its binding logic
 * emitted, and command buffers bind them to OpenGL binding points for each draw.
 * <p>
 * Values are kept along with artifacts because the artifact of a texture does not describe its
 * sampler state if the sampler has no OpenGL object, as for {@code GlTexture}.
 */
public class GlDescriptorSet extends AbstractDescriptorSet {

    private final long id = GlEngine.nextSyntheticHandle();
    private final Map<Integer, Object[]> values = new HashMap<>();
    private final Map<Integer, Object[]> artifacts = new HashMap<>();
    private int version = 0;

    GlDescriptorSet(GlDescriptorPool pool, DescriptorSetLayout layout) {
        super(pool, layout);
        for (Map.Entry<Integer, DescriptorSetLayout.Binding> e : layout.getBindings().entrySet()) {
            values.put(e.getKey(), new Object[e.getValue().getDescriptors()]);
            artifacts.put(e.getKey(), new Object[e.getValue().getDescriptors()]);
        }
    }

    @Override
    protected <T> void write(int binding, int start, BindingLogic<Object, T> logic, List<T> artifacts, List<Object> values) {
        Object[] v = this.values.get(binding), a = this.artifacts.get(binding);
        for (int i = 0; i < artifacts.size(); i++) {
            a[start + i] = artifacts.get(i);
            v[start + i] = values.get(i);
        }
    }

    @Override
    protected void flushWrites() {
        version++;
    }

    /**
     * Returns the value of a descriptor.
     *
     * @param binding binding index
     * @param element array element of the binding
     * @return value descriptor {@code element} of {@code binding} was last updated to
     */
    public Object getValue(int binding, int element) {
        Object[] v = values.get(binding);
        return v != null ? v[element] : null;
    }

    /**
     * Returns the artifact of a descriptor.
     *
     * @param binding binding index
     * @param element array element of the binding
     * @return artifact descriptor {@code element} of {@code binding} was last updated to
     */
    public Object getArtifact(int binding, int element) {
        Object[] a = artifacts.get(binding);
        return a != null ? a[element] : null;
    }

    /**
     * Returns the version of the set's contents.
     *
     * @return number that changes with every update writing descriptors
     */
    public int getVersion() {
        return version;
    }

    @Override
    public long getHandle() {
        return id;
    }

}
