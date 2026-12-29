package com.jme3.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.scene.Scene;

/**
 * Alpha below which a node's fragments are discarded.
 */
public class AlphaDiscardThreshold extends Property<Float> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public AlphaDiscardThreshold(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
