package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.descriptors.DescriptorSetLayout;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Descriptor set layout of an OpenGL engine: only the bindings, which pipeline layouts map to
 * OpenGL binding points.
 */
public class GlDescriptorSetLayout implements DescriptorSetLayout {

    private final long id = GlEngine.nextSyntheticHandle();
    private final Map<Integer, Binding> bindings;
    private final ResourceLifecycle lifecycle;

    GlDescriptorSetLayout(GlEngine engine, Map<Integer, Binding> bindings) {
        this.bindings = Collections.unmodifiableMap(new TreeMap<>(bindings));
        lifecycle = new ResourceLifecycle(this, () -> {});
        engine.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public long getHandle() {
        return id;
    }

    @Override
    public Map<Integer, Binding> getBindings() {
        return bindings;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
