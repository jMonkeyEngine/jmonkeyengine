package com.jme3.vulkan.scene.properties;

import com.jme3.texture.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Texture a node's glow color is multiplied by.
 */
public class GlowMap extends Property<Texture> {

    public GlowMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getAvailableNodeSlots()));
    }
}
