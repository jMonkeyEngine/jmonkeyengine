package com.jme3.scene.properties;

import com.jme3.image.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Packed texture scaling a node's {@link Roughness} by its green channel and its {@link Metallic} by its blue channel, as glTF packs them.
 */
public class MetallicRoughnessMap extends Property<Texture> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public MetallicRoughnessMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
