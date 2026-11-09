package com.jme3.vulkan.util.pointer;

@Deprecated
public interface Pointer <T> extends Memory<T> {

    void addDownstream(Memory<? super T> ptr);

}
