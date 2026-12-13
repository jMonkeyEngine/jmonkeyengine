package com.jme3.vulkan.pipeline;

import com.jme3.vulkan.formats.EnumInterpreter;

public enum Topology {

    LineList,
    LineStrip,
    LineLoop,
    TriangleList(true),
    PatchList(true),
    PointList,
    LineListAdjacency,
    LineStripAdjacency,
    TriangleFan(true),
    TriangleListAdjacency(true),
    TriangleStrip(true),
    TriangleStripAdjacency(true);

    private final boolean triangular;

    Topology() {
        this(false);
    }

    Topology(boolean triangular) {
        this.triangular = triangular;
    }

    public boolean isTriangular() {
        return triangular;
    }

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getTopologyEnum(this);
    }

}
