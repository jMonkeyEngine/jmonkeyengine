package com.jme3.pipeline;

import com.jme3.util.Flag;

/**
 * Color components written to an attachment.
 */
public enum ColorComponent implements Flag<ColorComponent> {

    /** Red. */
    R,
    /** Green. */
    G,
    /** Blue. */
    B,
    /** Alpha. */
    A,
    /**
     * Every component.
     */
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
