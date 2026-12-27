package com.jme3.vulkan.pipeline;

import com.jme3.vulkan.util.Flag;

public enum ColorComponent implements Flag<ColorComponent> {

    R, G, B, A,
    All(0b1111);

    private final int bits;

    ColorComponent() {
        this.bits = 1 << ordinal();
    }

    ColorComponent(int bits) {
        this.bits = bits;
    }

    @Override
    public int bits() {
        return bits;
    }

}
