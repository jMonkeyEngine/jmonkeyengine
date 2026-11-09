package com.jme3.vulkan.mesh.attributes;

import com.jme3.util.struct.Struct;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.mesh.VertexAttr;

public final class SingleAttrStruct <T> extends Struct<VertexAttr> {

    private final VertexAttr<T> field;

    public SingleAttrStruct(String name, T alias) {
        add(field = new VertexAttr<>(name, alias));
    }

    public SingleAttrStruct(String name, T alias, Format... formats) {
        add(field = new VertexAttr<>(name, alias, formats));
    }

    public VertexAttr<T> get() {
        return field;
    }

}
