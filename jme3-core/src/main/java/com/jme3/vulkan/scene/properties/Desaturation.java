package com.jme3.vulkan.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Amount a node's color is blended toward gray, from 0 (unchanged) to 1 (fully gray).
 */
public class Desaturation extends Property<Float> {

    public Desaturation(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getAvailableNodeSlots()));
    }
}
