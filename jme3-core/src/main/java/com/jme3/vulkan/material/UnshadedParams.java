package com.jme3.vulkan.material;

import com.jme3.math.ColorRGBA;
import com.jme3.util.struct.LayoutField;
import com.jme3.util.struct.Struct;

@Deprecated
public class UnshadedParams extends Struct {

    public final LayoutField<ColorRGBA> color = new LayoutField<>(new ColorRGBA());
    public final LayoutField<ColorRGBA> glowColor = new LayoutField<>(new ColorRGBA());
    public final LayoutField<Boolean> vertexColor = new LayoutField<>(false);
    public final LayoutField<Float> pointSize = new LayoutField<>(1.0f);
    public final LayoutField<Boolean> seperateTexCoord = new LayoutField<>(false);
    public final LayoutField<Boolean> useInstancing = new LayoutField<>(false);
    public final LayoutField<Float> alphaDiscardThreshold = new LayoutField<>(0.0f);
    public final LayoutField<Float> desaturation = new LayoutField<>(0.0f);

    public UnshadedParams() {
        add(color, glowColor, vertexColor, pointSize, seperateTexCoord,
                  useInstancing, alphaDiscardThreshold, desaturation);
    }

}
