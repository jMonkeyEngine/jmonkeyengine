package com.jme3.util.struct;

/**
 * Struct with a GLSL layout name, which can be declared in generated shaders.
 */
public abstract class ShadeableStruct extends Struct {

    private final String layout;

    /**
     * Creates a shadeable struct.
     *
     * @param layout name of the GLSL layout, such as {@code std140}
     */
    public ShadeableStruct(String layout) {
        this.layout = layout;
    }

    /**
     * Returns the layout.
     *
     * @return layout
     */
    public String getLayout() {
        return layout;
    }

}
