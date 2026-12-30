package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.pipeline.ColorComponent;
import com.jme3.scene.Scene;
import com.jme3.util.Flag;

/**
 * Per-node override of a {@link PipelineKey}'s
 * color write mask.
 */
public class ColorWriteMask extends Property<Flag<ColorComponent>> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public ColorWriteMask(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
