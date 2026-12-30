package com.jme3.util;

/**
 * Class whose {@link #equals(Object)} and {@link #hashCode()} are based on
 * the enclosed object's identity rather than the enclosed object's equals
 * and hashcode methods.
 *
 * @param <T> type of the enclosed object
 */
public class IdentityKey<T> {

    private final T key;

    /**
     * Creates a key.
     *
     * @param key enclosed object
     */
    public IdentityKey(T key) {
        this.key = key;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        IdentityKey that = (IdentityKey)o;
        return key == that.key;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(key);
    }

    /**
     * Returns the enclosed object.
     *
     * @return enclosed object
     */
    public T get() {
        return key;
    }

}
