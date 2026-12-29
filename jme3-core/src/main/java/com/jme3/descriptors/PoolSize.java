package com.jme3.descriptors;

/**
 * Number of descriptors of a type a {@link DescriptorPool} has room for.
 */
public class PoolSize {

    private final DescriptorType type;
    private final int size;

    /**
     * Creates a pool size.
     *
     * @param type descriptor type
     * @param size number of descriptors
     */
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
