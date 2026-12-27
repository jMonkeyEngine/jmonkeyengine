package com.jme3.vulkan.pipeline;

import com.jme3.vulkan.util.Flag;

public enum PipelineStage implements Flag<PipelineStage> {

    TopOfPipe,
    ColorAttachmentOutput,
    AllCommands,
    AllGraphics,
    EarlyFragmentTests,
    BottomOfPipe,
    ComputeShader,
    DrawIndirect,
    FragmentShader,
    GeometryShader,
    Host,
    LateFragmentTests,
    TessellationControlShader,
    TessellationEvalShader,
    Transfer,
    VertexInput,
    VertexShader,
    None(0);

    private final int bits;

    PipelineStage() {
        this.bits = 1 << ordinal();
    }

    PipelineStage(int bits) {
        this.bits = bits;
    }

    @Override
    public int bits() {
        return bits;
    }

}
