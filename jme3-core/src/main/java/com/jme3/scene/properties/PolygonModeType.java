package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.pipeline.PolygonMode;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link PolygonMode}. Suffixed {@code Type}, like {@link Scene.MeshType}, since
 * {@link PolygonMode} is already the name of the value this holds.
 */
public class PolygonModeType extends Property<PolygonMode> {

    public PolygonModeType(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
