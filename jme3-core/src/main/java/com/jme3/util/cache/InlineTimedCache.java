package com.jme3.util.cache;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cache whose entries expire a fixed time after they were last put or accessed.
 *
 * <p>Expired entries are evicted inline, during later calls on the cache, rather than by a
 * background thread. Values implementing {@link Freeable} are notified when evicted.
 *
 * @param <K> key type
 * @param <E> element type
 */
@Deprecated
public class InlineTimedCache<K, E> implements Cache<K, E> {

    private final Map<K, Entry<K, E>> entries;
    private final Queue<Entry<K, E>> evictionQueue = new ArrayDeque<>();
    private long duration;

    /**
     * Creates a cache backed by a hash map.
     *
     * @param durationMillis time in milliseconds an entry lives after its last access
     */
    public InlineTimedCache(long durationMillis) {
        this(new HashMap<>(), durationMillis);
    }

    /**
     * Creates a cache backed by a map.
     *
     * @param entryMap backing map
     * @param durationMillis time in milliseconds an entry lives after its last access
     */
    protected InlineTimedCache(Map<K, Entry<K, E>> entryMap, long durationMillis) {
        this.entries = entryMap;
        this.duration = durationMillis;
    }

    /**
     * Creates a cache that compares keys by identity.
     *
     * @param durationMillis time in milliseconds an entry lives after its last access
     * @param <K> key type
     * @param <E> element type
     * @return new cache
     */
    public static <K, E> InlineTimedCache<K, E> identity(long durationMillis) {
        return new InlineTimedCache<>(new IdentityHashMap<>(), durationMillis);
    }

    /**
     * Creates a cache backed by a concurrent map.
     *
     * @param durationMillis time in milliseconds an entry lives after its last access
     * @param <K> key type
     * @param <E> element type
     * @return new cache
     */
    public static <K, E> InlineTimedCache<K, E> concurrent(long durationMillis) {
        return new InlineTimedCache<>(new ConcurrentHashMap<>(), durationMillis);
    }

    @Override
    public E put(K key, E value) {
        Entry<K, E> e = new Entry<>(key, value, duration);
        evictionQueue.add(e);
        Entry<K, E> prev = entries.put(key, e);
        if (prev != null) {
            prev.evict(this);
            return prev.getValue();
        }
        return null;
    }

    @Override
    public E get(Object key) {
        Entry<K, E> e = entries.get(key);
        if (e != null) {
            e.refresh(duration);
            evictionQueue.add(e);
            e.duplicated++;
        }
        evict();
        return e != null ? e.getValue() : null;
    }

    @Override
    public E computeIfAbsent(K key, Function<? super K, ? extends E> compute) {
        E e = get(key);
        if (e == null) {
            Entry<K, E> newEntry = new Entry<>(key, compute.apply(key), duration);
            evictionQueue.add(newEntry);
            entries.put(key, newEntry);
            e = newEntry.getValue();
        }
        return e;
    }

    @Override
    public void clear() {
        for (Entry<K, E> e : evictionQueue) {
            e.evict(this);
        }
        evictionQueue.clear();
        entries.clear();
    }

    @Override
    public int size() {
        return entries.size();
    }

    @Override
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    @Override
    public boolean containsKey(Object key) {
        return entries.containsKey(key);
    }

    @Override
    public boolean containsValue(Object value) {
        for (Entry<K, E> e : evictionQueue) {
            if (e.getValue().equals(value)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public E remove(Object key) {
        Entry<K, E> rem = entries.remove(key);
        if (rem != null) {
            rem.evict(this);
            return rem.getValue();
        }
        return null;
    }

    @Override
    public void putAll(Map<? extends K, ? extends E> m) {
        for (Map.Entry<? extends K, ? extends E> e : m.entrySet()) {
            put(e.getKey(), e.getValue());
        }
    }

    @Override
    public Set<K> keySet() {
        return entries.keySet();
    }

    @Override
    public Collection<E> values() {
        return entries.values().stream().map(Entry::getValue).collect(Collectors.toCollection(ArrayList::new));
    }

    @Override
    public Set<Map.Entry<K, E>> entrySet() {
        return new HashSet<>(entries.values());
    }

    /**
     * Evicts expired values from this cache until an unexpired value is encountered.
     */
    public void evict() {
        long time = System.currentTimeMillis();
        while (!evictionQueue.isEmpty()) {
            if (evictionQueue.peek().expired(time)) {
                Entry<K, E> e = evictionQueue.poll();
                if (e.duplicated <= 0 && !e.dead) {
                    entries.remove(e.getKey());
                    e.evict(this);
                } else {
                    e.duplicated--;
                }
            } else break;
        }
    }

    @Override
    public void flush() {
        long time = System.currentTimeMillis();
        for (int i = 0, l = evictionQueue.size(); i < l; i++) {
            Entry<K, E> e = evictionQueue.poll();
            assert e != null;
            if (!e.expired(time)) {
                evictionQueue.add(e);
            }
            if (e.duplicated-- == 0) {
                e.evict(this);
            }
        }
    }

    /**
     * Sets the duration in milliseconds since the last interaction that
     * a value is considered expired.
     *
     * @param durationMillis duration in milliseconds
     */
    public void setDuration(long durationMillis) {
        this.duration = durationMillis;
    }

    /**
     * Gets the duration in milliseconds.
     *
     * @return duration
     * @see #setDuration(long)
     */
    public long getDuration() {
        return duration;
    }

    /**
     * Entry of the cache with its eviction time.
     *
     * @param <K> key type
     * @param <E> element type
     */
    protected static class Entry <K, E> implements Map.Entry<K, E> {

        private final K key;
        private E value;
        private long evictionTime;
        private int duplicated = 0;
        private boolean dead = false;

        /**
         * Creates an entry.
         *
         * @param key key
         * @param value value
         * @param duration time in milliseconds until it expires
         */
        protected Entry(K key, E value, long duration) {
            this.key = key;
            this.value = value;
            this.evictionTime = System.currentTimeMillis() + duration;
        }

        /**
         * Resets the expiry time.
         *
         * @param duration time in milliseconds until it expires
         */
        public void refresh(long duration) {
            evictionTime = System.currentTimeMillis() + duration;
        }

        /**
         * Tests whether the entry is due to leave the eviction queue.
         *
         * @param time current time in milliseconds
         * @return true if expired, dead, or queued more than once
         */
        public boolean expired(long time) {
            return time >= evictionTime || duplicated > 0 || dead;
        }

        /**
         * Evicts the entry, notifying a {@link Freeable} value the first time.
         *
         * @param cache cache evicting it
         */
        public void evict(InlineTimedCache<?, ?> cache) {
            if (!dead && value instanceof Freeable) {
                ((Freeable)value).onCacheEviction(cache, key);
            }
            dead = true;
        }

        @Override
        public K getKey() {
            return key;
        }

        @Override
        public E getValue() {
            return value;
        }

        @Override
        public E setValue(E value) {
            E old = this.value;
            this.value = value;
            return old;
        }

    }

}
