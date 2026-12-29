package com.jme3.scene.properties;

import com.jme3.image.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Texture a node's glow color is multiplied by.
 */
public class GlowMap extends Property<Texture> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public GlowMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
