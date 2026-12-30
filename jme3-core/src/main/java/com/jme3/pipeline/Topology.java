package com.jme3.pipeline;

import com.jme3.formats.EnumInterpreter;

/**
 * How vertices are assembled into primitives.
 */
public enum Topology {

    /** Separate lines from each pair of vertices. */
    LineList,
    /** Connected lines. */
    LineStrip,
    /** Connected lines, closed back to the first vertex. */
    LineLoop,
    /**
     * Separate triangles from each three vertices.
     */
    TriangleList(true),
    /**
     * Patches for tessellation.
     */
    PatchList(true),
    /** Separate points. */
    PointList,
    /** Separate lines with adjacency. */
    LineListAdjacency,
    /** Connected lines with adjacency. */
    LineStripAdjacency,
    /**
     * Triangles sharing the first vertex.
     */
    TriangleFan(true),
    /**
     * Separate triangles with adjacency.
     */
    TriangleListAdjacency(true),
    /**
     * Connected triangles, each sharing an edge with the previous one.
     */
    TriangleStrip(true),
    /**
     * Connected triangles with adjacency.
     */
    TriangleStripAdjacency(true);

    private final boolean triangular;

    Topology() {
        this(false);
    }

    Topology(boolean triangular) {
        this.triangular = triangular;
    }

    /**
     * Returns the triangular flag.
     *
     * @return triangular flag
     */
    public boolean isTriangular() {
        return triangular;
    }

    /**
     * Returns the graphics API value of this topology.
     *
     * @param interpreter translates engine enums to graphics API values
     * @return API value
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getTopologyEnum(this);
    }

}
