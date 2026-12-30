package com.jme3.pipeline;

import com.jme3.util.Flag;

/**
 * Kinds of memory access, used to synchronize with barriers.
 */
public enum Access implements Flag<Access> {

    /** Writes to color attachments. */
    ColorAttachmentWrite,
    /** Reads from color attachments, such as for blending. */
    ColorAttachmentRead,
    /** Writes by the host. */
    HostWrite,
    /** Reads by the host. */
    HostRead,
    /** Reads of index buffers. */
    IndexRead,
    /** Writes to depth/stencil attachments. */
    DepthStencilAttachmentWrite,
    /** Reads from depth/stencil attachments. */
    DepthStencilAttachmentRead,
    /** Reads of indirect command parameters. */
    IndirectCommandRead,
    /** Reads of input attachments. */
    InputAttachmentRead,
    /** Any write. */
    MemoryWrite,
    /** Any read. */
    MemoryRead,
    /** Writes by shaders. */
    ShaderWrite,
    /** Reads by shaders. */
    ShaderRead,
    /** Writes by transfer operations. */
    TransferWrite,
    /** Reads by transfer operations. */
    TransferRead,
    /** Reads of uniform buffers. */
    UniformRead,
    /** Reads of vertex attributes. */
    VertexAttributeRead;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
