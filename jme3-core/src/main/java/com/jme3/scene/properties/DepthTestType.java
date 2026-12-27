package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.pipeline.graphics.DepthTest;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link DepthTest} state (test/write enabled, compare op, bias enabled). Suffixed
 * {@code Type}, like {@link Scene.MeshType}, since {@link DepthTest} is already the name of
 * the value this holds.
 */
public class DepthTestType extends Property<DepthTest> {

    public DepthTestType(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
