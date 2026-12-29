package com.jme3.scene.properties;

import com.jme3.image.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Texture of the light a node emits, multiplied by its {@link Emissive} color if it has one.
 */
public class EmissiveMap extends Property<Texture> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public EmissiveMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
