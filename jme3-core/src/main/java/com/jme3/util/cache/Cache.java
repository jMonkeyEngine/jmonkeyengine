package com.jme3.util.cache;

import java.util.Map;

/**
 * Map whose entries may be evicted.
 *
 * @param <K> key type
 * @param <E> element type
 */
public interface Cache <K, E> extends Map<K, E> {

    /**
     * Evicts entries from the cache.
     */
    void flush();

}
