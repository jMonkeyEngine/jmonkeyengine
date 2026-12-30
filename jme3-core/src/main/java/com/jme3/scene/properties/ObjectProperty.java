package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * {@link Property} of object values.
 *
 * @param <T> value type
 */
public class ObjectProperty <T> extends Property<T> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public ObjectProperty(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
