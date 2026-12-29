package com.jme3.util;

/**
 * Handle to a resource, released when closed.
 *
 * @param <T> resource type
 */
public interface ResourceHandle<T> extends AutoCloseable {

    @Override
    void close();

    /**
     * Returns the resource.
     *
     * @return resource
     */
    T get();

}
