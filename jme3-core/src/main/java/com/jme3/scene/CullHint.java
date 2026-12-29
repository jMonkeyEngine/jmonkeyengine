package com.jme3.scene;

/**
 * Whether a node is culled against the camera frustum.
 */
public enum CullHint {

    /** Inherits the hint of the parent. */
    Inherit,
    /** Always culled, so never rendered. */
    Always,
    /** Never culled. */
    Never,
    /** Culled if its bounds are outside the frustum. */
    Dynamic

}
