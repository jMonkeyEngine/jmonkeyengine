package com.jme3.vulkan.scene.properties;

import com.jme3.util.collections.DynamicFloatArray;
import com.jme3.vulkan.scene.Scene;

/**
 * Convention of a node's {@link NormalMap}: -1 for DirectX style normal maps, whose green channel points down, or 1 for OpenGL style ones.
 */
public class NormalType extends Property<Float> {
    public NormalType(Scene scene) {
        super(scene, () -> new DynamicFloatArray(scene.getNodeCapacity()));
    }
}
