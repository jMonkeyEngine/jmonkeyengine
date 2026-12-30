package com.jme3.util.collections;

/**
 * Reserves keyed slots from a pool.
 *
 * @param <K> key type
 */
public interface ReservationPool <K> {

    /**
     * Reserves a slot.
     *
     * @return key of the slot
     */
    K acquire();

    /**
     * Releases a slot.
     *
     * @param key key of the slot
     */
    void release(K key);

}
