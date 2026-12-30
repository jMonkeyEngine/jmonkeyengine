package com.jme3.image;

import com.jme3.util.Flag;

/**
 * Uses a format supports, as reported by the device.
 */
public enum FormatFeature implements Flag<FormatFeature> {

    /** Usable as a depth/stencil attachment. */
    DepthStencilAttachment,
    /** Usable as a blit destination. */
    BlitDst,
    /** Usable as a blit source. */
    BlitSrc,
    /** Usable as a color attachment. */
    ColorAttachment,
    /** Usable as a color attachment with blending. */
    ColorAttachmentBlend,
    /** Usable as a sampled image. */
    SampledImage,
    /** Sampled images can be filtered linearly. */
    SampledImageFilterLinear,
    /** Usable as a storage image with atomic operations. */
    StorageImageAtomic,
    /** Usable as a storage image. */
    StorageImage,
    /** Usable as a storage texel buffer with atomic operations. */
    StorageTexelBufferAtomic,
    /** Usable as a storage texel buffer. */
    StorageTexelBuffer,
    /** Usable as a uniform texel buffer. */
    UniformTexelBuffer,
    /** Usable as a vertex buffer format. */
    VertexBuffer;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
