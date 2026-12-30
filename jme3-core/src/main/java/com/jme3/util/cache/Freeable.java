package com.jme3.util.cache;

/**
 * Cached value notified when it is evicted from an {@link InlineTimedCache}.
 */
public interface Freeable {

    /**
     * Called when this value is evicted.
     *
     * @param cache cache it was evicted from
     * @param key key it was stored under
     */
    void onCacheEviction(InlineTimedCache<?, ?> cache, Object key);

}
