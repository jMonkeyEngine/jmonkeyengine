package com.jme3.util;

/**
 * {@link AutoCloseable} whose {@link #close()} throws no checked exception.
 */
public interface SafeCloseable extends AutoCloseable {

    @Override
    void close();

}
