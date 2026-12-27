package com.jme3.scene.properties;

import com.jme3.material.PipelineKey;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.vulkan.pipeline.graphics.ColorBlendAttachment;
import com.jme3.scene.Scene;

/**
 * Per-node override of a {@link PipelineKey}'s
 * {@link ColorBlendAttachment} state.
 */
public class Blend extends Property<ColorBlendAttachment> {

    public Blend(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
