package com.jme3.vulkan.scene.properties;

import com.jme3.texture.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Texture of the light a node emits, multiplied by its {@link Emissive} color if it has one.
 */
public class EmissiveMap extends Property<Texture> {
    public EmissiveMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
