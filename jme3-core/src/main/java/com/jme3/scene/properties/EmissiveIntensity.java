package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.scene.Scene;

/**
 * Scale applied to the light a node emits.
 */
public class EmissiveIntensity extends Property<Float> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public EmissiveIntensity(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
