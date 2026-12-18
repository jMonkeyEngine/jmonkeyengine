package com.jme3.vulkan.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Power the alpha of a node's {@link Emissive} color and {@link EmissiveMap} is raised to.
 */
public class EmissivePower extends Property<Float> {
    public EmissivePower(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
