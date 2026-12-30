package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.pipeline.CullMode;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link CullMode}. Suffixed {@code Type}, like {@code Scene}'s private {@code MeshType}, since
 * {@link CullMode} is already the name of the value this holds.
 */
public class CullModeType extends Property<CullMode> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public CullModeType(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
