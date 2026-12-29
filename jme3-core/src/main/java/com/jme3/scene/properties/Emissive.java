package com.jme3.scene.properties;

import com.jme3.math.ColorRGBA;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Color a node emits regardless of lighting. Its alpha is raised to the {@link EmissivePower} before the color is scaled by the {@link EmissiveIntensity}.
 */
public class Emissive extends Property<ColorRGBA> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public Emissive(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
