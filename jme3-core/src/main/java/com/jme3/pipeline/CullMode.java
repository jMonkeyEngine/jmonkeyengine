package com.jme3.pipeline;

import com.jme3.util.Flag;

public enum CullMode implements Flag<CullMode> {

    None, Back, Front, FrontAndBack;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
