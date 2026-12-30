package com.jme3.descriptors;

import com.jme3.util.destruction.Destructable;
import com.jme3.util.Flag;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;


/**
 * Pool that {@link DescriptorSet descriptor sets} are allocated from, created by
 * {@link com.jme3.backend.Engine#createDescriptorPool(int, Flag, PoolSize...)}. The pool lives
 * until it or its engine is destroyed; destroying the pool frees every set allocated from it.
 */
public interface DescriptorPool extends Destructable {

    /**
     * Flags a pool is created with.
     */
    enum Create implements Flag<Create> {

        /** Allows sets to be freed individually. */
        FreeDescriptorSets;

        @Override
        public int bits() {
            return 1 << ordinal();
        }

    }

    /**
     * Returns the native handle.
     *
     * @return native pool handle, or 0 if the graphics API has no such object
     */
    long getHandle();

    /**
     * Allocates a set.
     *
     * @param layout layout of the set
     * @return the set, or empty if the pool is out of space
     */
    default Optional<DescriptorSet> allocateSet(DescriptorSetLayout layout) {
        return allocateSets(Collections.singletonList(layout)).map(s -> s[0]);
    }

    /**
     * Allocates a {@link DescriptorSet} for each {@link DescriptorSetLayout} provided.
     *
     * @param layouts layouts to allocate DescriptorSets with
     * @return allocated DescriptorSets, in the same order as {@code layouts}
     */
    default Optional<DescriptorSet[]> allocateSets(DescriptorSetLayout... layouts) {
        return allocateSets(Arrays.asList(layouts));
    }

    /**
     * Allocates a {@link DescriptorSet} for each {@link DescriptorSetLayout} provided.
     *
     * @param layouts layouts to allocate DescriptorSets with
     * @return allocated sets in the same order as {@code layouts}, or {@link Optional#empty()} if the
     * pool ran out of memory
     * @throws RuntimeException if an error occurs allocating the sets other than the pool running
     * out of memory
     */
    Optional<DescriptorSet[]> allocateSets(List<DescriptorSetLayout> layouts);

    /**
     * Resets this pool. All allocated descriptor sets are freed.
     */
    void free();

    /**
     * Frees all descriptor sets in {@code set}. Requires that this pool be created with
     * {@link Create#FreeDescriptorSets}.
     *
     * @param sets sets to free
     * @throws IllegalStateException if this pool was not created with {@link Create#FreeDescriptorSets}
     */
    void free(Collection<DescriptorSet> sets);

    /**
     * Frees all descriptor sets in {@code sets}.
     *
     * @param sets sets to free
     */
    default void free(DescriptorSet... sets) {
        free(Arrays.asList(sets));
    }

    /**
     * Returns the creation flags.
     *
     * @return flags this pool was created with
     */
    Flag<Create> getFlags();

}
