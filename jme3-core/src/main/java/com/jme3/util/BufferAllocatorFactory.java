package com.jme3.util;

import com.jme3.system.Annotations.Internal;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The factory of buffer allocators.
 *
 * @author JavaSaBR
 */
@Internal
public class BufferAllocatorFactory {

    /** System property naming the {@link BufferAllocator} implementation class. */
    public static final String PROPERTY_BUFFER_ALLOCATOR_IMPLEMENTATION = "com.jme3.BufferAllocatorImplementation";

    private static final Logger LOGGER = Logger.getLogger(BufferAllocatorFactory.class.getName());

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private BufferAllocatorFactory() {
    }

    /**
     * Creates the buffer allocator named by {@link #PROPERTY_BUFFER_ALLOCATOR_IMPLEMENTATION},
     * defaulting to {@link ReflectionAllocator}.
     *
     * @return buffer allocator
     */
    @Internal
    protected static BufferAllocator create() {

        final String className = System.getProperty(PROPERTY_BUFFER_ALLOCATOR_IMPLEMENTATION, ReflectionAllocator.class.getName());
        try {
            return (BufferAllocator) Class.forName(className).getDeclaredConstructor().newInstance();
        } catch (final Throwable e) {
            LOGGER.log(Level.WARNING, "Unable to access {0}", className);
            return new PrimitiveAllocator();
        }
    }
}
