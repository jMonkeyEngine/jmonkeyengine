package com.jme3.vulkan.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Scale applied to the light a node emits.
 */
public class EmissiveIntensity extends Property<Float> {
    public EmissiveIntensity(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
