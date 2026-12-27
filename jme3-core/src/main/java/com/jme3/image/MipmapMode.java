package com.jme3.image;

import com.jme3.formats.EnumInterpreter;
import com.jme3.texture.GlTexture;

public enum MipmapMode {

    Linear, Nearest;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getMipmapModeEnum(this);
    }

    public static MipmapMode of(GlTexture.MinFilter min) {
        switch (min) {
            case NearestLinearMipMap:
            case Trilinear: return Linear;
            default: return Nearest;
        }
    }

}
