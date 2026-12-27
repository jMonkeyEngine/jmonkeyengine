package com.jme3.descriptors;

import com.jme3.descriptors.DescriptorPool;
import com.jme3.descriptors.DescriptorSet;
import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.descriptors.DynamicBindingLogic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * {@link DescriptorSet} that keeps the resources assigned to each binding, and the artifact last
 * written for each, on the host. On {@link #update()}, every run of consecutive descriptors of a
 * binding whose artifact changed is handed to {@link #write(int, int, BindingLogic, List, List)};
 * the backend writes the runs to the device in {@link #flushWrites()}.
 */
public abstract class AbstractDescriptorSet implements DescriptorSet {

    private final DescriptorPool pool;
    private final DescriptorSetLayout layout;
    /**
     * Per binding: the resource of each descriptor at even indices, followed by the artifact last
     * written for it at the next odd index.
     */
    private final Map<Integer, Object[]> resources = new HashMap<>();
    // binding slots with dynamic offsets in ascending order, the index of each one's first offset,
    // and the number of offsets
    private final int[] dynamicBindings;
    private final int[] dynamicIndices;
    private final int dynamicOffsetCount;

    protected AbstractDescriptorSet(DescriptorPool pool, DescriptorSetLayout layout) {
        this.pool = pool;
        this.layout = layout;
        dynamicBindings = layout.getBindings().entrySet().stream()
                .filter(e -> e.getValue().getType().isDynamicOffsets())
                .mapToInt(Map.Entry::getKey).sorted().toArray();
        dynamicIndices = new int[dynamicBindings.length];
        int count = 0;
        for (int i = 0; i < dynamicBindings.length; i++) {
            DescriptorSetLayout.Binding b = layout.getBindings().get(dynamicBindings[i]);
            if (!(b.getLogic() instanceof DynamicBindingLogic)) {
                throw new IllegalArgumentException("Binding " + dynamicBindings[i] + " has dynamic offsets, but its logic is not a "
                        + DynamicBindingLogic.class.getSimpleName() + ".");
            }
            dynamicIndices[i] = count;
            count += b.getDescriptors();
        }
        dynamicOffsetCount = count;
    }

    private Object[] getResources(int binding) {
        return resources.computeIfAbsent(binding, k -> {
            DescriptorSetLayout.Binding b = layout.getBindings().get(binding);
            if (b == null) {
                throw new IllegalArgumentException("Layout has no binding " + binding + ".");
            }
            return new Object[b.getDescriptors() * 2];
        });
    }

    @Override
    public void set(int binding, int element, Object value) {
        getResources(binding)[element * 2] = value;
    }

    @Override
    public void set(int binding, int firstElement, Collection<Object> values) {
        Object[] array = getResources(binding);
        int i = firstElement * 2;
        for (Object o : values) {
            array[i] = o;
            i += 2;
        }
    }

    @Override
    public void update() {
        boolean any = false;
        for (Map.Entry<Integer, DescriptorSetLayout.Binding> e : layout.getBindings().entrySet()) {
            any |= collectWrites(e.getKey(), e.getValue().getLogic(), getResources(e.getKey()));
        }
        if (any) {
            flushWrites();
        }
    }

    @Override
    public boolean updateNeeded() {
        for (Map.Entry<Integer, DescriptorSetLayout.Binding> e : layout.getBindings().entrySet()) {
            Object[] bound = getResources(e.getKey());
            for (int i = 0; i < bound.length; i += 2) {
                Object artifact = e.getValue().getLogic().emit(bound[i]);
                if (!Objects.equals(artifact, bound[i + 1])) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public int getDynamicOffsetCount() {
        return dynamicOffsetCount;
    }

    @Override
    public int getDynamicOffsetIndex(int binding) {
        int i = Arrays.binarySearch(dynamicBindings, binding);
        return i >= 0 ? dynamicIndices[i] : -1;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void getDynamicOffsets(int[] store, int start) {
        for (int i = 0; i < dynamicBindings.length; i++) {
            int binding = dynamicBindings[i];
            DynamicBindingLogic<Object, ?> logic = (DynamicBindingLogic<Object, ?>)layout.getBindings().get(binding).getLogic();
            Object[] bound = getResources(binding);
            for (int j = 0, k = start + dynamicIndices[i]; j < bound.length; j += 2, k++) {
                store[k] = logic.dynamicOffset(bound[j]);
            }
        }
    }

    @Override
    public void copyResourcesTo(DescriptorSet target) {
        if (!(target instanceof AbstractDescriptorSet) || target.getLayout() != layout) {
            throw new IllegalArgumentException("Descriptor sets have different layouts.");
        }
        AbstractDescriptorSet t = (AbstractDescriptorSet)target;
        for (Map.Entry<Integer, Object[]> e : t.resources.entrySet()) {
            Object[] src = resources.get(e.getKey());
            Object[] dst = e.getValue();
            for (int i = 0; i < dst.length; i += 2) {
                dst[i] = src != null ? src[i] : null;
            }
        }
        for (Map.Entry<Integer, Object[]> e : resources.entrySet()) {
            Object[] src = e.getValue();
            Object[] dst = t.resources.computeIfAbsent(e.getKey(), k -> new Object[src.length]);
            for (int i = 0; i < src.length; i += 2) {
                dst[i] = src[i];
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T> boolean collectWrites(int binding, BindingLogic<Object, T> logic, Object[] bound) {
        boolean any = false;
        int start = -1;
        List<T> artifacts = null;
        List<Object> values = null;
        for (int i = 0; i < bound.length; i += 2) {
            T artifact = logic.emit(bound[i]);
            if (Objects.equals(artifact, bound[i + 1])) {
                if (artifacts != null) {
                    write(binding, start, logic, artifacts, values);
                    artifacts = null;
                    values = null;
                }
                continue;
            }
            bound[i + 1] = artifact;
            if (artifacts == null) {
                start = i / 2;
                artifacts = new ArrayList<>();
                values = new ArrayList<>();
            }
            artifacts.add(artifact);
            values.add(bound[i]);
            any = true;
        }
        if (artifacts != null) {
            write(binding, start, logic, artifacts, values);
        }
        return any;
    }

    /**
     * Records a run of consecutive changed descriptors of one binding, to be written to the device
     * by the next {@link #flushWrites()}.
     *
     * @param binding binding slot
     * @param start index of the first descriptor of the run within the binding
     * @param logic logic of the binding
     * @param artifacts artifacts of the run, in descriptor order (elements may be null)
     * @param values resources the artifacts were emitted from, in descriptor order (elements may be
     *               null, e.g. where the logic substituted a placeholder)
     * @param <T> artifact type
     */
    protected abstract <T> void write(int binding, int start, BindingLogic<Object, T> logic, List<T> artifacts, List<Object> values);

    /**
     * Writes every run recorded since the last flush to the device.
     */
    protected abstract void flushWrites();

    @Override
    public DescriptorPool getPool() {
        return pool;
    }

    @Override
    public DescriptorSetLayout getLayout() {
        return layout;
    }

}
