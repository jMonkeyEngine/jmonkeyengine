package com.jme3.vulkan.material;

import com.jme3.math.ColorRGBA;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructField;

@Deprecated
public class UnshadedParams extends Struct<StructField> {

    public final Field<ColorRGBA> color = new Field<>(new ColorRGBA());
    public final Field<ColorRGBA> glowColor = new Field<>(new ColorRGBA());
    public final Field<Boolean> vertexColor = new Field<>(false);
    public final Field<Float> pointSize = new Field<>(1.0f);
    public final Field<Boolean> seperateTexCoord = new Field<>(false);
    public final Field<Boolean> useInstancing = new Field<>(false);
    public final Field<Float> alphaDiscardThreshold = new Field<>(0.0f);
    public final Field<Float> desaturation = new Field<>(0.0f);

    public UnshadedParams() {
        add(color, glowColor, vertexColor, pointSize, seperateTexCoord,
                  useInstancing, alphaDiscardThreshold, desaturation);
    }

}
