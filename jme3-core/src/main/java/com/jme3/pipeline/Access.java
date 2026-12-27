package com.jme3.pipeline;

import com.jme3.util.Flag;

public enum Access implements Flag<Access> {

    ColorAttachmentWrite,
    ColorAttachmentRead,
    HostWrite,
    HostRead,
    IndexRead,
    DepthStencilAttachmentWrite,
    DepthStencilAttachmentRead,
    IndirectCommandRead,
    InputAttachmentRead,
    MemoryWrite,
    MemoryRead,
    ShaderWrite,
    ShaderRead,
    TransferWrite,
    TransferRead,
    UniformRead,
    VertexAttributeRead;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
