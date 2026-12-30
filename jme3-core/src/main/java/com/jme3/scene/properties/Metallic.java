package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.scene.Scene;

/**
 * Metallic factor of a node's material.
 */
public class Metallic extends Property<Float> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public Metallic(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
