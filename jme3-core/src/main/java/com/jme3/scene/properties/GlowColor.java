package com.jme3.scene.properties;

import com.jme3.math.ColorRGBA;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Color a node glows with.
 */
public class GlowColor extends Property<ColorRGBA> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public GlowColor(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
