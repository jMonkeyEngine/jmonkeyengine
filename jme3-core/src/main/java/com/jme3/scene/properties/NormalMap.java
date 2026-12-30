package com.jme3.scene.properties;

import com.jme3.image.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Normal map of a node's material.
 */
public class NormalMap extends Property<Texture> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public NormalMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
