package com.jme3.vulkan.pipeline;

import com.jme3.vulkan.util.Flag;

public enum CullMode implements Flag<CullMode> {

    None, Back, Front, FrontAndBack;

    @Override
    public int bits() {
        return 1 << ordinal();
    }

}
