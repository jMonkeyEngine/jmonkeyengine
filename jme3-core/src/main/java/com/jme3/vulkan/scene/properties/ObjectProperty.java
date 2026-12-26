package com.jme3.vulkan.scene.properties;

import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.scene.Scene;

public class ObjectProperty <T> extends Property<T> {

    public ObjectProperty(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
