package com.jme3.util;

import java.util.HashMap;
import java.util.Map;

/**
 * Builder filling a map fluently.
 *
 * @param <K> key type
 * @param <E> value type
 * @param <T> map type
 */
public class MapBuilder <K, E, T extends Map<K, E>> {

    private final T map;

    /**
     * Creates a builder for a map.
     *
     * @param map map to fill
     */
    public MapBuilder(T map) {
        this.map = map;
    }

    /**
     * Creates a builder for a map, clearing it first.
     *
     * @param <K> key type
     * @param <E> value type
     * @param <T> map type
     * @param map map to fill
     * @return builder
     */
    public static <K, E, T extends Map<K, E>> MapBuilder<K, E, T> build(T map) {
        map.clear();
        return new MapBuilder<>(map);
    }

    /**
     * Creates a builder for a new hash map.
     *
     * @param <K> key type
     * @param <E> value type
     * @return builder
     */
    public static <K, E> MapBuilder<K, E, Map<K, E>> build() {
        return new MapBuilder<>(new HashMap<>());
    }

    /**
     * Puts an entry.
     *
     * @param key key
     * @param value value
     * @return {@code this}
     */
    public MapBuilder<K, E, T> put(K key, E value) {
        map.put(key, value);
        return this;
    }

    /**
     * Returns the map.
     *
     * @return map
     */
    public T get() {
        return map;
    }

}
