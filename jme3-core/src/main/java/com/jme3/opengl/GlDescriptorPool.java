package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.descriptors.DescriptorPool;
import com.jme3.vulkan.descriptors.DescriptorSet;
import com.jme3.vulkan.descriptors.DescriptorSetLayout;
import com.jme3.vulkan.util.Flag;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Descriptor pool of an OpenGL engine. Descriptor sets are host objects, so the pool only limits
 * how many sets are allocated at once, like a Vulkan pool.
 */
public class GlDescriptorPool implements DescriptorPool {

    private final long id = GlEngine.nextSyntheticHandle();
    private final int maxSets;
    private final Flag<Create> flags;
    private final ResourceLifecycle lifecycle;
    private int allocated = 0;

    GlDescriptorPool(GlEngine engine, int maxSets, Flag<Create> flags) {
        this.maxSets = maxSets;
        this.flags = flags;
        lifecycle = new ResourceLifecycle(this, () -> {});
        engine.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public long getHandle() {
        return id;
    }

    @Override
    public synchronized Optional<DescriptorSet[]> allocateSets(List<DescriptorSetLayout> layouts) {
        if (allocated + layouts.size() > maxSets) {
            return Optional.empty();
        }
        DescriptorSet[] sets = new DescriptorSet[layouts.size()];
        for (int i = 0; i < sets.length; i++) {
            sets[i] = new GlDescriptorSet(this, layouts.get(i));
        }
        allocated += sets.length;
        return Optional.of(sets);
    }

    @Override
    public synchronized void free() {
        allocated = 0;
    }

    @Override
    public synchronized void free(Collection<DescriptorSet> sets) {
        if (!flags.contains(Create.FreeDescriptorSets)) {
            throw new UnsupportedOperationException("Pool does not support freeing individual sets.");
        }
        allocated = Math.max(0, allocated - sets.size());
    }

    @Override
    public Flag<Create> getFlags() {
        return flags;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
