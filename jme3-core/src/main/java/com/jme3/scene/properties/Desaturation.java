package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.scene.Scene;

/**
 * Amount a node's color is blended toward gray, from 0 (unchanged) to 1 (fully gray).
 */
public class Desaturation extends Property<Float> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public Desaturation(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
