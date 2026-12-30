package com.jme3.pipeline;

import com.jme3.util.Flag;

/**
 * Which faces of polygons are culled.
 */
public enum CullMode implements Flag<CullMode> {

    /** No faces are culled. */
    None,
    /** Back faces are culled. */
    Back,
    /** Front faces are culled. */
    Front,
    /** Every face is culled. */
    FrontAndBack;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
