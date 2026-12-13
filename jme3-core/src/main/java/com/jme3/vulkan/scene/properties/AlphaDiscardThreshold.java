package com.jme3.vulkan.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Alpha below which a node's fragments are discarded.
 */
public class AlphaDiscardThreshold extends Property<Float> {

    public AlphaDiscardThreshold(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getAvailableNodeSlots()));
    }
}
