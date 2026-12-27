package com.jme3.vulkan;

import com.jme3.vulkan.util.Flag;

public enum FormatFeature implements Flag<FormatFeature> {

    DepthStencilAttachment,
    BlitDst,
    BlitSrc,
    ColorAttachment,
    ColorAttachmentBlend,
    SampledImage,
    SampledImageFilterLinear,
    StorageImageAtomic,
    StorageImage,
    StorageTexelBufferAtomic,
    StorageTexelBuffer,
    UniformTexelBuffer,
    VertexBuffer;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
