package com.jme3.scene.properties;

import com.jme3.texture.Texture;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

public class NormalMap extends Property<Texture> {

    public NormalMap(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
