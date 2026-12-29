package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicArray;
import com.jme3.scene.Component;
import com.jme3.scene.InheritMode;
import com.jme3.scene.PropertyListener;
import com.jme3.scene.Scene;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Scene component holding a value of type {@code T} for each node.
 *
 * <p>Each node has a local value, set with {@link #set(int, Object)}, and a world value, read with
 * {@link #get(int)}. The world value is the local value, unless the node inherits its parent's
 * world value through the {@link InheritMode inherit modes} of the node and its parent. Listeners
 * are told whenever a world value changes.
 *
 * @param <T> value type
 */
public abstract class Property <T> implements Component {

    private static final int PUSH = 0;
    private static final int PULL = 1;
    private static final int IGNORE_PARENT = 2;
    private static final int WORLD_PUSH = 3;
    private static final int FLAG_COUNT = 4;

    private final Scene scene;
    private final DynamicArray<T> localValues, worldValues;
    private final BitSet flags = new BitSet();
    private final Collection<PropertyListener<T>> listeners = new ArrayList<>();

    /**
     * Creates a property.
     *
     * @param scene scene of the nodes
     * @param localValues storage of the local values
     * @param worldValues storage of the world values
     */
    public Property(Scene scene, DynamicArray<T> localValues, DynamicArray<T> worldValues) {
        this.scene = scene;
        this.localValues = localValues;
        this.worldValues = worldValues;
    }

    /**
     * Creates a property.
     *
     * @param scene scene of the nodes
     * @param arraySupplier creates the storage of the local and world values
     */
    public Property(Scene scene, Supplier<DynamicArray<T>> arraySupplier) {
        this(scene, arraySupplier.get(), arraySupplier.get());
    }

    /**
     * Sets the local value of a node, updating the world values of it and its descendants.
     *
     * @param node node id
     * @param value value, or null
     */
    public void set(int node, T value) {
        if (!Objects.equals(localValues.get(node), value)) {
            localValues.set(node, value);
            updateWorld(node);
        }
    }

    /**
     * Gets the value of {@code node}: its own value, or the value it inherits from its parent
     * according to the {@link InheritMode inherit modes} involved.
     *
     * @param node node id
     * @return value of {@code node}, or null if it has none
     */
    public T get(int node) {
        return worldValues.get(node);
    }

    /**
     * Tests whether a node has no world value.
     *
     * @param node node id
     * @return true if null
     */
    public boolean isNull(int node) {
        return worldValues.isNull(node);
    }

    /**
     * Sets how a node inherits values from, and passes them to, its relatives.
     *
     * @param node node id
     * @param mode inherit mode
     * @return {@code mode}
     */
    public InheritMode setInheritMode(int node, InheritMode mode) {
        int n = node * FLAG_COUNT;
        switch (mode) {
            case Off: {
                flags.clear(n + PULL);
                flags.clear(n + PUSH);
                flags.clear(n + IGNORE_PARENT);
            } break;
            case Pull: {
                flags.set(n + PULL);
                flags.clear(n + PUSH);
                flags.clear(n + IGNORE_PARENT);
            } break;
            case Push: {
                flags.clear(n + PULL);
                flags.set(n + PUSH);
                flags.clear(n + IGNORE_PARENT);
            } break;
            case OffIgnoreParent: {
                flags.clear(n + PULL);
                flags.clear(n + PUSH);
                flags.set(n + IGNORE_PARENT);
            } break;
            case PushIgnoreParent: {
                flags.clear(n + PULL);
                flags.set(n + PUSH);
                flags.set(n + IGNORE_PARENT);
            } break;
        }
        updateWorld(node);
        return mode;
    }

    /**
     * Adds a listener told when a world value changes.
     *
     * @param listener listener
     */
    public void addListener(PropertyListener<T> listener) {
        listeners.add(listener);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void merge(Scene src, int[] nodes) {
        Property<T> prop = src.getComponent(getClass());
        for (int i : src) {
            set(nodes[i], prop.get(i));
        }
    }

    @Override
    public void onNodeDestroyed(int node) {
        int n = node * FLAG_COUNT;
        flags.clear(n, n + FLAG_COUNT);
        localValues.set(node, null);
        // node ids are reused, so the old value must not linger; descendents were already
        // detached from node and updated through onParentChanged
        if (!worldValues.isNull(node)) {
            worldValues.set(node, null);
            notifyListeners(node);
        }
    }

    @Override
    public void onParentChanged(int node, int oldParent) {
        updateWorld(node);
    }

    /**
     * Recomputes the value of {@code node} and of its descendents, and notifies listeners of
     * each node whose value changed. A node takes its parent's value instead of its own if it
     * {@link InheritMode#Pull pulls} or is pushed to, and does not ignore its parent; a node is
     * pushed to if its parent {@link InheritMode#Push pushes} or is itself pushed to, so pushes
     * reach every descendent that does not ignore its parent, along with that descendent's own
     * descendents. A parent without a value is not inherited from.
     *
     * @param node node whose own value, inherit mode, or parent changed
     */
    protected void updateWorld(int node) {
        Scene.DepthFirstIterator it = scene.depthFirst(node);
        for (int n : it) {
            int parent = scene.getParentId(n);
            boolean inherits = parent >= 0 && !isFlag(n, IGNORE_PARENT);
            boolean pushed = inherits && (isFlag(parent, PUSH) || isFlag(parent, WORLD_PUSH));
            T newValue = localValues.get(n);
            if ((pushed || inherits && isFlag(n, PULL)) && !worldValues.isNull(parent)) {
                newValue = worldValues.get(parent);
            }
            boolean changed = !Objects.equals(worldValues.get(n), newValue);
            boolean pushChanged = isFlag(n, WORLD_PUSH) != pushed;
            // store before notifying, so listeners read the new value
            worldValues.set(n, newValue);
            flags.set(n * FLAG_COUNT + WORLD_PUSH, pushed);
            if (changed) {
                notifyListeners(n);
            } else if (n != node && !pushChanged) {
                // nothing descendents inherit from n changed; node's own flags may have,
                // so its children are always visited
                it.skipChildren();
            }
        }
    }

    private void notifyListeners(int node) {
        for (PropertyListener<T> l : listeners) {
            l.onPropertyChanged(this, node);
        }
    }

    private boolean isFlag(int node, int flag) {
        return flags.get(node * FLAG_COUNT + flag);
    }

}
