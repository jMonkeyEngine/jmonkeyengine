package com.jme3.util.struct;

public abstract class ShadeableStruct extends Struct {

    private final String layout;

    public ShadeableStruct(String layout) {
        this.layout = layout;
    }

    public String getLayout() {
        return layout;
    }

}
