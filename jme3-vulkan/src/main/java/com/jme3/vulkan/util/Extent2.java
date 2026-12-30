package com.jme3.vulkan.util;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkExtent2D;

/**
 * Mutable two-dimensional extent, such as the size of an image in pixels.
 */
@Deprecated
public final class Extent2 {

    /** Width and height. */
    public int x, y;

    /**
     * Creates a zero extent.
     */
    public Extent2() {
        this(0, 0);
    }

    /**
     * Creates an extent.
     *
     * @param x width
     * @param y height
     */
    public Extent2(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Creates an extent from a Vulkan struct.
     *
     * @param vk Vulkan extent
     */
    public Extent2(VkExtent2D vk) {
        this.x = vk.width();
        this.y = vk.height();
    }

    /**
     * Sets the extent.
     *
     * @param x width
     * @param y height
     * @return this
     */
    public Extent2 set(int x, int y) {
        this.x = x;
        this.y = y;
        return this;
    }

    /**
     * Sets the extent from a Vulkan struct.
     *
     * @param vk Vulkan extent
     * @return this
     */
    public Extent2 set(VkExtent2D vk) {
        this.x = vk.width();
        this.y = vk.height();
        return this;
    }

    /**
     * Sets the width.
     *
     * @param x width
     * @return this
     */
    public Extent2 setX(int x) {
        this.x = x;
        return this;
    }

    /**
     * Sets the height.
     *
     * @param y height
     * @return this
     */
    public Extent2 setY(int y) {
        this.y = y;
        return this;
    }

    /**
     * Creates a Vulkan struct with this extent.
     *
     * @param stack memory stack to allocate on
     * @return Vulkan extent
     */
    public VkExtent2D toStruct(MemoryStack stack) {
        return VkExtent2D.malloc(stack).set(x, y);
    }

    /**
     * Returns the width.
     *
     * @return width
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the height.
     *
     * @return height
     */
    public int getY() {
        return y;
    }

}
