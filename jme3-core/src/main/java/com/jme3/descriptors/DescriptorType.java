package com.jme3.descriptors;

import com.jme3.formats.EnumInterpreter;

/**
 * Kind of resource a descriptor refers to.
 */
public enum DescriptorType {

    /** Uniform buffer. */
    UniformBuffer,
    /**
     * Uniform buffer with a dynamic offset.
     */
    UniformBufferDynamic(true),
    /** Storage buffer. */
    StorageBuffer,
    /**
     * Storage buffer with a dynamic offset.
     */
    StorageBufferDynamic(true),
    /** Image combined with a sampler. */
    CombinedImageSampler,
    /** Sampler. */
    Sampler,
    /** Image read through a separate sampler. */
    SampledImage,
    /** Framebuffer attachment read by a subpass. */
    InputAttachment,
    /** Image read and written by shaders. */
    StorageImage,
    /** Texel buffer read and written by shaders. */
    StorageTexelBuffer,
    /** Texel buffer read by shaders. */
    UniformTexelBuffer;

    private final boolean dynamicOffsets;

    DescriptorType() {
        this(false);
    }

    DescriptorType(boolean dynamicOffsets) {
        this.dynamicOffsets = dynamicOffsets;
    }

    /**
     * Translates this type to an API value.
     *
     * @param interpreter API interpreter
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getDescriptorTypeEnum(this);
    }

    /**
     * Returns the dynamic offsets flag.
     *
     * @return dynamic offsets flag
     */
    public boolean isDynamicOffsets() {
        return dynamicOffsets;
    }

}
