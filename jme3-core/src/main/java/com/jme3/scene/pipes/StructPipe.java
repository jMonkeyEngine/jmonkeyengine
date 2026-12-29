package com.jme3.scene.pipes;

import com.jme3.util.struct.*;
import com.jme3.scene.Scene;
import com.jme3.scene.Component;
import com.jme3.scene.properties.Property;
import com.jme3.scene.PropertyListener;

import java.util.*;
import java.util.function.Function;

/**
 * Scene component writing node properties into a struct per node in a list.
 *
 * <p>Subclasses map properties to struct fields with {@code map}. Each node is given an element of
 * the list when first needed.
 *
 * @param <T> struct type
 */
public abstract class StructPipe <T extends Struct> implements Component {

    private final Scene scene;
    private final StructList<T> array;
    // slot of each node plus one, by node id; 0 for nodes without a slot
    private int[] slotMapping = new int[0];
    private final BitSet filledSlots = new BitSet();
    private final Collection<PropertyReceiver> receivers = new ArrayList<>();

    /**
     * Creates the pipe.
     *
     * @param scene scene the pipe belongs to
     * @param array list holding the structs
     */
    public StructPipe(Scene scene, StructList<T> array) {
        this.scene = scene;
        this.array = array;
    }

    /**
     * Writes {@code property} of each node into {@code field} of the node's struct. A node
     * without the property keeps whatever the field last held, so shaders should not read it.
     *
     * @param property property to write
     * @param field field of the struct to write it into
     * @param <E> property value type
     * @param <P> property type
     */
    protected final <E, P extends Property<E>> void map(Class<P> property, Function<T, ValueField<E>> field) {
        map(property, field, null);
    }

    /**
     * Writes {@code property} of each node into {@code field} of the node's struct, or
     * {@code defaultValue} if the node does not have the property.
     *
     * @param property property to write
     * @param field field of the struct to write it into
     * @param defaultValue value written for nodes without the property, or null to leave the
     *                     field as it is
     * @param <E> property value type
     * @param <P> property type
     */
    protected final <E, P extends Property<E>> void map(Class<P> property, Function<T, ValueField<E>> field, E defaultValue) {
        receivers.add(new PropertyReceiver<>(property, field, defaultValue).register());
    }

    private int acquireSlot(int node) {
        int slot = filledSlots.nextClearBit(0);
        filledSlots.set(slot);
        if (node >= slotMapping.length) {
            slotMapping = Arrays.copyOf(slotMapping, Math.max(node + 1, slotMapping.length * 2));
        }
        slotMapping[node] = slot + 1;
        array.ensureLength(slot + 1);
        for (PropertyReceiver r : receivers) {
            r.update(node);
        }
        return slot;
    }

    /**
     * Returns a node's struct, acquiring one if needed.
     *
     * @param node node id
     * @return the struct
     */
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
        int slot = slotOf(node);
        return slot >= 0 ? slot : acquireSlot(node);
    }

    /**
     * @return slot of {@code node}, or -1 if it has none
     */
    private int slotOf(int node) {
        return node < slotMapping.length ? slotMapping[node] - 1 : -1;
    }

    @Override
    public void onNodeDestroyed(int node) {
        int slot = slotOf(node);
        if (slot >= 0) {
            slotMapping[node] = 0;
            filledSlots.clear(slot);
        }
    }

    /**
     * Returns the array.
     *
     * @return array
     */
    public StructArray<T> getArray() {
        return array;
    }

    private class PropertyReceiver <E, P extends Property<E>> implements PropertyListener<E> {

        private final Class<P> type;
        private final Function<T, ValueField<E>> field;
        private final E defaultValue;

        public PropertyReceiver(Class<P> type, Function<T, ValueField<E>> field, E defaultValue) {
            this.type = type;
            this.field = field;
            this.defaultValue = defaultValue;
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
            int slot = slotOf(node);
            E value = property.get(node);
            if (value == null) {
                // without a default, the field keeps its old value, which shaders should not read
                value = defaultValue;
            }
            if (slot >= 0 && value != null) {
                field.apply(array.index(slot)).set(value);
            }
        }

    }

}
