package com.jme3.image;

import com.jme3.formats.EnumInterpreter;
import com.jme3.texture.GlTexture;

public enum FilterMode {

    Linear, Nearest;

    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getFilterModeEnum(this);
    }

    public static FilterMode of(GlTexture.MinFilter min) {
        switch (min) {
            case BilinearNearestMipMap:
            case BilinearNoMipMaps:
            case Trilinear: return Linear;
            default: return Nearest;
        }
    }

    public static FilterMode of(GlTexture.MagFilter mag) {
        if (mag == GlTexture.MagFilter.Bilinear) return Linear;
        else return Nearest;
    }

}
