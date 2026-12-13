package com.jme3.vulkan.scene.properties;

import com.jme3.math.ColorRGBA;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Color a node glows with.
 */
public class GlowColor extends Property<ColorRGBA> {

    public GlowColor(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getAvailableNodeSlots()));
    }
}
