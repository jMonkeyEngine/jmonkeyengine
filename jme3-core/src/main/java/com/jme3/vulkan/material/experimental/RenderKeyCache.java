package com.jme3.vulkan.material.experimental;

import com.jme3.vulkan.scene.Component;
import com.jme3.vulkan.scene.PropertyListener;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.Property;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A scene's cache of the {@link RenderKey render keys} its nodes are drawn with, so techniques
 * only make a node's key again once something it was made from changes, instead of every frame.
 * <p>
 * Keys are held in {@link Table tables}, each created by a technique for one context its keys are
 * made in, such as a viewport. A node's keys are removed from every table when its mesh changes,
 * when a property type {@link #watch watched} by any technique changes for it, and when it is
 * destroyed. Anything else a key is made from must either tell tables apart or be followed by
 * {@link #invalidate(int) invalidating} the keys made from it.
 * <p>
 * Equal keys put in a table are replaced by a single shared instance, so comparing the keys of
 * nodes drawn together usually stops at identity.
 */
public final class RenderKeyCache implements Component {

    private final Scene scene;
    private final Map<Class<?>, Watcher<?>> watchers = new HashMap<>();
    private final List<Table<?>> tables = new ArrayList<>();

    private RenderKeyCache(Scene scene) {
        this.scene = scene;
        scene.addMeshListener((property, node) -> invalidate(node));
    }

    /**
     * Gets the cache of {@code scene}, creating it if the scene has none.
     *
     * @param scene scene
     * @return the scene's cache
     */
    public static RenderKeyCache get(Scene scene) {
        return scene.getComponent(RenderKeyCache.class);
    }

    /**
     * Removes a node's keys whenever its value of property type {@code type} changes, including
     * a value it inherits.
     *
     * @param type property type keys are made from
     */
    public void watch(Class<? extends Property<?>> type) {
        watcher(type).values = true;
    }

    /**
     * Removes a node's keys whenever it gains or loses a value of property type {@code type}, but
     * not when only the value changes, for keys that only depend on whether the node has one. A
     * type also {@link #watch watched} for its values is watched for its values.
     *
     * @param type property type keys depend on the presence of
     */
    public void watchPresence(Class<? extends Property<?>> type) {
        watcher(type);
    }

    private Watcher<?> watcher(Class<? extends Property<?>> type) {
        Watcher<?> w = watchers.get(type);
        if (w == null) {
            Property<?> property = scene.getComponent(type);
            w = listen(property);
            watchers.put(type, w);
        }
        return w;
    }

    private <T> Watcher<T> listen(Property<T> property) {
        Watcher<T> w = new Watcher<>();
        property.addListener(w);
        return w;
    }

    /**
     * Creates an empty table of keys, which is kept up to date until {@link #removeTable removed}.
     *
     * @return new table
     */
    public <K> Table<K> createTable() {
        Table<K> t = new Table<>();
        tables.add(t);
        return t;
    }

    /**
     * Removes {@code table} and every key in it.
     *
     * @param table table created by this cache
     */
    public void removeTable(Table<?> table) {
        if (tables.remove(table)) {
            table.clear();
        }
    }

    /**
     * Removes the keys of {@code node} from every table, e.g. when something they were made from
     * that is not watched changes for it.
     *
     * @param node node id
     */
    public void invalidate(int node) {
        for (Table<?> t : tables) {
            t.remove(node);
        }
    }

    /**
     * Removes every key from every table.
     */
    public void invalidateAll() {
        for (Table<?> t : tables) {
            t.clear();
        }
    }

    @Override
    public void onNodeDestroyed(int node) {
        invalidate(node);
        for (Watcher<?> w : watchers.values()) {
            w.known.clear(node);
        }
    }

    /**
     * The keys made in one context, by node.
     *
     * @param <K> key type
     */
    public static final class Table<K> {

        private Object[] keys = new Object[64];
        // the instance shared by equal keys, and the number of nodes holding it
        private final Map<K, Shared<K>> shared = new HashMap<>();

        private Table() {}

        /**
         * @param node node id
         * @return key of {@code node}, or null if it has none
         */
        @SuppressWarnings("unchecked")
        public K get(int node) {
            return node < keys.length ? (K)keys[node] : null;
        }

        /**
         * Puts {@code key} as the key of {@code node}, replacing any key it had. If the table
         * holds a key equal to {@code key}, that key is put instead.
         *
         * @param node node id
         * @param key key, whose hash and equality must not change
         * @return the key put, equal to {@code key}
         */
        public K put(int node, K key) {
            Shared<K> s = shared.computeIfAbsent(key, Shared::new);
            s.users++;
            if (node >= keys.length) {
                keys = Arrays.copyOf(keys, Math.max(node + 1, keys.length * 2));
            }
            remove(node);
            keys[node] = s.key;
            return s.key;
        }

        @SuppressWarnings("unchecked")
        private void remove(int node) {
            if (node < keys.length && keys[node] != null) {
                K old = (K)keys[node];
                keys[node] = null;
                Shared<K> s = shared.get(old);
                if (--s.users == 0) {
                    shared.remove(old);
                }
            }
        }

        private void clear() {
            Arrays.fill(keys, null);
            shared.clear();
        }

    }

    private static final class Shared<K> {

        private final K key;
        private int users;

        private Shared(K key) {
            this.key = key;
        }

    }

    /**
     * Removes the keys of nodes whose value of a property changes, or only those whose value
     * appears or disappears, unless watching values.
     */
    private final class Watcher<T> implements PropertyListener<T> {

        private boolean values;
        // nodes whose presence is known since an earlier change, and whether they have a value
        private final BitSet known = new BitSet(), present = new BitSet();

        @Override
        public void onPropertyChanged(Property<T> property, int node) {
            boolean has = !property.isNull(node);
            if (values || !known.get(node) || present.get(node) != has) {
                invalidate(node);
            }
            known.set(node);
            present.set(node, has);
        }

    }

}
