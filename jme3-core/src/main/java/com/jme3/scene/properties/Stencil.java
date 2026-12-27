package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.pipeline.graphics.StencilTest;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link StencilTest} state.
 */
public class Stencil extends Property<StencilTest> {

    public Stencil(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
