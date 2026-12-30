package com.jme3.renderer;

import java.util.Objects;

/**
 * @deprecated use {@link com.jme3.math.Vector4i} instead.
 */
@Deprecated
public class ScissorArea implements Cloneable {

    private int x, y, width, height;

    /**
     * Creates a scissor area.
     */
    public ScissorArea() {}

    /**
     * Creates a copy of an area.
     *
     * @param area area to copy
     */
    public ScissorArea(ScissorArea area) {
        this(area.x, area.y, area.width, area.height);
    }

    /**
     * Creates an area.
     *
     * @param x x coordinate of the lower left corner
     * @param y y coordinate of the lower left corner
     * @param width width
     * @param height height
     */
    public ScissorArea(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        ScissorArea that = (ScissorArea) o;
        return x == that.x && y == that.y && width == that.width && height == that.height;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, width, height);
    }

    @Override
    public ScissorArea clone() {
        try {
            return (ScissorArea)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Copies an area.
     *
     * @param area area to copy
     * @return this area
     */
    public ScissorArea set(ScissorArea area) {
        this.x = area.x;
        this.y = area.y;
        this.width = area.width;
        this.height = area.height;
        return this;
    }

    /**
     * Sets the area.
     *
     * @param x x coordinate of the lower left corner
     * @param y y coordinate of the lower left corner
     * @param width width
     * @param height height
     * @return this area
     */
    public ScissorArea set(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        return this;
    }

    /**
     * Sets {@code x}.
     *
     * @param x new value
     * @return this
     */
    public ScissorArea setX(int x) {
        this.x = x;
        return this;
    }

    /**
     * Sets {@code y}.
     *
     * @param y new value
     * @return this
     */
    public ScissorArea setY(int y) {
        this.y = y;
        return this;
    }

    /**
     * Sets the width.
     *
     * @param width width
     * @return this
     */
    public ScissorArea setWidth(int width) {
        this.width = width;
        return this;
    }

    /**
     * Sets the height.
     *
     * @param height height
     * @return this
     */
    public ScissorArea setHeight(int height) {
        this.height = height;
        return this;
    }

    /**
     * Returns {@code x}.
     *
     * @return x
     */
    public int getX() {
        return x;
    }

    /**
     * Returns {@code y}.
     *
     * @return y
     */
    public int getY() {
        return y;
    }

    /**
     * Returns the width.
     *
     * @return width
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return height
     */
    public int getHeight() {
        return height;
    }

    /**
     * Returns an area to store a result in.
     *
     * @param store area to store in, or null for a new one
     * @return {@code store}, or a new area
     */
    public static ScissorArea storage(ScissorArea store) {
        return store != null ? store : new ScissorArea();
    }

}
