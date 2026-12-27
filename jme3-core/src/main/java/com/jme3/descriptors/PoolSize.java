package com.jme3.descriptors;

public class PoolSize {

    private final DescriptorType type;
    private final int size;

    public PoolSize(DescriptorType type, int size) {
        this.type = type;
        this.size = size;
    }

    public DescriptorType getType() {
        return type;
    }

    public int getSize() {
        return size;
    }

}
