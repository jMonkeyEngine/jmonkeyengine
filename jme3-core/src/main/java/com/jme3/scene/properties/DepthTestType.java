package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.pipeline.graphics.DepthTest;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link DepthTest} state (test/write enabled, compare op, bias enabled). Suffixed
 * {@code Type}, like {@code Scene}'s private {@code MeshType}, since {@link DepthTest} is already the name of
 * the value this holds.
 */
public class DepthTestType extends Property<DepthTest> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public DepthTestType(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
