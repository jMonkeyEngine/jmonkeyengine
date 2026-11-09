package com.jme3.vulkan.util;

@Deprecated
public interface AgnosticEnum<T extends IntEnum> extends IntEnum<T> {

    T set(int enumVal);

}
