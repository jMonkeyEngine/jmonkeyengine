package com.jme3.pipeline;

import com.jme3.util.Flag;

/**
 * Stages of the pipeline, used to synchronize with barriers.
 */
public enum PipelineStage implements Flag<PipelineStage> {

    /** Start of the pipeline, before any work. */
    TopOfPipe,
    /** Output of color attachment values, including blending. */
    ColorAttachmentOutput,
    /** Every command. */
    AllCommands,
    /** Every graphics stage. */
    AllGraphics,
    /** Depth and stencil tests before fragment shading. */
    EarlyFragmentTests,
    /** End of the pipeline, after all work. */
    BottomOfPipe,
    /** Compute shaders. */
    ComputeShader,
    /** Reads of indirect command parameters. */
    DrawIndirect,
    /** Fragment shaders. */
    FragmentShader,
    /** Geometry shaders. */
    GeometryShader,
    /** Host accesses. */
    Host,
    /** Depth and stencil tests after fragment shading. */
    LateFragmentTests,
    /** Tessellation control shaders. */
    TessellationControlShader,
    /** Tessellation evaluation shaders. */
    TessellationEvalShader,
    /** Transfer operations. */
    Transfer,
    /** Reads of vertex and index buffers. */
    VertexInput,
    /** Vertex shaders. */
    VertexShader,
    /**
     * No stage.
     */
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
