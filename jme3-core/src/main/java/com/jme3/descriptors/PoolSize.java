package com.jme3.descriptors;

public class PoolSize {

    private final DescriptorType type;
    private final int size;

    public PoolSize(DescriptorType type, int size) {
        this.type = type;
        this.size = size;
    }

    /**
     * Returns the type.
     *
     * @return type
     */
    public DescriptorType getType() {
        return type;
    }

    /**
     * Returns the size.
     *
     * @return size
     */
    public int getSize() {
        return size;
    }

}
