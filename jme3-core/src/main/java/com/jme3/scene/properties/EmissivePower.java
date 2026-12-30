package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.scene.Scene;

/**
 * Power the alpha of a node's {@link Emissive} color and {@link EmissiveMap} is raised to.
 */
public class EmissivePower extends Property<Float> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public EmissivePower(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
