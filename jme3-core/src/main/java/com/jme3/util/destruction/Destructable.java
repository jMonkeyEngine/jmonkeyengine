package com.jme3.util.destruction;

/**
 * Object whose native resources are destroyed through a {@link ResourceLifecycle}.
 */
public interface Destructable {

    /**
     * Returns the lifecycle of this object's resources.
     *
     * @return lifecycle
     */
    ResourceLifecycle getLifecycle();

    /**
     * Destroys this object's resources, once the lifecycle allows.
     */
    default void destroy() {
        getLifecycle().destroy();
    }

}
