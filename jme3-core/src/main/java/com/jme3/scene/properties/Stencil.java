package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.pipeline.graphics.StencilTest;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link StencilTest} state.
 */
public class Stencil extends Property<StencilTest> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public Stencil(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
