package com.jme3.vulkan.scene.pipes;

import com.jme3.util.struct.*;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.Component;
import com.jme3.vulkan.scene.properties.Property;
import com.jme3.vulkan.scene.PropertyListener;

import java.util.*;
import java.util.function.Function;

public abstract class StructPipe <T extends Struct> implements Component {

    private final Scene scene;
    private final StructList<T> array;
    private final Map<Integer, Integer> slotMapping = new HashMap<>();
    private final BitSet filledSlots = new BitSet();
    private final Collection<PropertyReceiver> receivers = new ArrayList<>();

    public StructPipe(Scene scene, StructList<T> array) {
        this.scene = scene;
        this.array = array;
    }

    protected final <E, P extends Property<E>> void map(Class<P> property, Function<T, ValueField<E>> field) {
        receivers.add(new PropertyReceiver<>(property, field).register());
    }

    private int acquireSlot(int node) {
        int slot = filledSlots.nextClearBit(0);
        filledSlots.set(slot);
        slotMapping.put(node, slot);
        array.ensureLength(slot + 1);
        for (PropertyReceiver r : receivers) {
            r.update(node);
        }
        return slot;
    }

    public T get(int node) {
        return array.index(getSlot(node));
    }

    /**
     * Gets the index of {@code node}'s element in the {@link #getArray() array}, acquiring one
     * filled with the node's current property values if it has none yet. Shaders reading the
     * whole array use this index to find the node's element.
     *
     * @param node node id
     * @return element index of {@code node}
     */
    public int getSlot(int node) {
        Integer slot = slotMapping.get(node);
        return slot != null ? slot : acquireSlot(node);
    }

    @Override
    public void onNodeDestroyed(int node) {
        Integer slot = slotMapping.remove(node);
        if (slot != null) {
            filledSlots.clear(slot);
        }
    }

    public StructArray<T> getArray() {
        return array;
    }

    private class PropertyReceiver <E, P extends Property<E>> implements PropertyListener<E> {

        private final Class<P> type;
        private final Function<T, ValueField<E>> field;

        public PropertyReceiver(Class<P> type, Function<T, ValueField<E>> field) {
            this.type = type;
            this.field = field;
        }

        public PropertyReceiver<E, P> register() {
            scene.getComponent(type).addListener(this);
            return this;
        }

        public void update(int node) {
            onPropertyChanged(scene.getComponent(type), node);
        }

        @Override
        public void onPropertyChanged(Property<E> property, int node) {
            Integer slot = slotMapping.get(node);
            E value = property.get(node);
            // a node without the property keeps the field's old value; shaders should not read it
            if (slot != null && value != null) {
                field.apply(array.index(slot)).set(value);
            }
        }

    }

}
