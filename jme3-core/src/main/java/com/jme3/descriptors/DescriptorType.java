package com.jme3.descriptors;

import com.jme3.formats.EnumInterpreter;

public enum DescriptorType {

    UniformBuffer,
    UniformBufferDynamic(true),
    StorageBuffer,
    StorageBufferDynamic(true),
    CombinedImageSampler,
    Sampler,
    SampledImage,
    InputAttachment,
    StorageImage,
    StorageTexelBuffer,
    UniformTexelBuffer;

    private final boolean dynamicOffsets;

    DescriptorType() {
        this(false);
    }

    DescriptorType(boolean dynamicOffsets) {
        this.dynamicOffsets = dynamicOffsets;
    }

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getDescriptorTypeEnum(this);
    }

    public boolean isDynamicOffsets() {
        return dynamicOffsets;
    }

}
