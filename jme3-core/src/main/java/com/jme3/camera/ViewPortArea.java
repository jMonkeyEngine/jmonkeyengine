package com.jme3.camera;

import com.jme3.export.*;
import com.jme3.renderer.ScissorArea;

import java.io.IOException;
import java.util.Objects;

/**
 * Area of a render target a viewport renders to, as fractions of the target's size, with a depth
 * range.
 */
public class ViewPortArea implements Cloneable, Savable {

    private float width, height;
    private float left = 0;
    private float right = 1;
    private float top = 0;
    private float bottom = 1;
    private float minDepth = 0;
    private float maxDepth = 1;

    /**
     * Creates a copy of an area.
     *
     * @param area area to copy
     */
    public ViewPortArea(ViewPortArea area) {
        set(area);
    }

    /**
     * Creates an area covering a whole target.
     *
     * @param width target width in pixels
     * @param height target height in pixels
     */
    public ViewPortArea(float width, float height) {
        setSize(width, height);
    }

    /**
     * Creates an area.
     *
     * @param width target width in pixels
     * @param height target height in pixels
     * @param left left edge, as a fraction of the width
     * @param right right edge, as a fraction of the width
     * @param top top edge, as a fraction of the height
     * @param bottom bottom edge, as a fraction of the height
     */
    public ViewPortArea(float width, float height, float left, float right, float top, float bottom) {
        setSize(width, height).setArea(left, right, top, bottom);
    }

    /**
     * Creates an area.
     *
     * @param width target width in pixels
     * @param height target height in pixels
     * @param left left edge, as a fraction of the width
     * @param right right edge, as a fraction of the width
     * @param top top edge, as a fraction of the height
     * @param bottom bottom edge, as a fraction of the height
     * @param minDepth minimum depth
     * @param maxDepth maximum depth
     */
    public ViewPortArea(float width, float height, float left, float right, float top, float bottom, float minDepth, float maxDepth) {
        set(width, height, left, right, top, bottom, minDepth, maxDepth);
    }

    @Override
    public void write(JmeExporter ex) throws IOException {
        OutputCapsule out = ex.getCapsule(this);
        out.write(width, "width", 0f);
        out.write(height, "height", 0f);
        out.write(left, "left", 0f);
        out.write(right, "right", 1f);
        out.write(top, "top", 0f);
        out.write(bottom, "bottom", 1f);
        out.write(minDepth, "minDepth", 0f);
        out.write(maxDepth, "maxDepth", 1f);
    }

    @Override
    public void read(JmeImporter im) throws IOException {
        InputCapsule in = im.getCapsule(this);
        width = in.readFloat("width", 0f);
        height = in.readFloat("height", 0f);
        left = in.readFloat("left", 0f);
        right = in.readFloat("right", 1f);
        top = in.readFloat("top", 0f);
        bottom = in.readFloat("bottom", 1f);
        minDepth = in.readFloat("minDepth", 0f);
        maxDepth = in.readFloat("maxDepth", 1f);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        ViewPortArea that = (ViewPortArea) o;
        return Float.compare(width, that.width) == 0
                && Float.compare(height, that.height) == 0
                && Float.compare(left, that.left) == 0
                && Float.compare(right, that.right) == 0
                && Float.compare(top, that.top) == 0
                && Float.compare(bottom, that.bottom) == 0
                && Float.compare(minDepth, that.minDepth) == 0
                && Float.compare(maxDepth, that.maxDepth) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(width, height, left, right, top, bottom, minDepth, maxDepth);
    }

    @Override
    public ViewPortArea clone() {
        try {
            return (ViewPortArea)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Converts to a scissor covering the whole target.
     *
     * @param store scissor to store the result in, or null for a new one
     * @return the scissor
     */
    @Deprecated
    public ScissorArea toScissor(ScissorArea store) {
        return ScissorArea.storage(store).set(0, 0, (int)width, (int)height);
    }

    /**
     * Copies another area.
     *
     * @param area area to copy
     * @return {@code this}
     */
    public ViewPortArea set(ViewPortArea area) {
        this.width = area.width;
        this.height = area.height;
        this.left = area.left;
        this.right = area.right;
        this.top = area.top;
        this.bottom = area.bottom;
        this.minDepth = area.minDepth;
        this.maxDepth = area.maxDepth;
        return this;
    }

    /**
     * Sets every value.
     *
     * @param width target width in pixels
     * @param height target height in pixels
     * @param left left edge, as a fraction of the width
     * @param right right edge, as a fraction of the width
     * @param top top edge, as a fraction of the height
     * @param bottom bottom edge, as a fraction of the height
     * @param minDepth minimum depth
     * @param maxDepth maximum depth
     * @return {@code this}
     */
    public ViewPortArea set(float width, float height, float left, float right, float top, float bottom, float minDepth, float maxDepth) {
        this.width = width;
        this.height = height;
        this.left = left;
        this.right = right;
        this.top = top;
        this.bottom = bottom;
        this.minDepth = minDepth;
        this.maxDepth = maxDepth;
        return this;
    }

    /**
     * Sets the target size.
     *
     * @param width target width in pixels
     * @param height target height in pixels
     * @return {@code this}
     */
    public ViewPortArea setSize(float width, float height) {
        this.width = width;
        this.height = height;
        return this;
    }

    /**
     * Sets the edges.
     *
     * @param left left edge, as a fraction of the width
     * @param right right edge, as a fraction of the width
     * @param top top edge, as a fraction of the height
     * @param bottom bottom edge, as a fraction of the height
     * @return {@code this}
     */
    public ViewPortArea setArea(float left, float right, float top, float bottom) {
        this.left = left;
        this.right = right;
        this.top = top;
        this.bottom = bottom;
        return this;
    }

    /**
     * Sets the depth range.
     *
     * @param min minimum depth
     * @param max maximum depth
     * @return {@code this}
     */
    public ViewPortArea setDepthRange(float min, float max) {
        this.minDepth = min;
        this.maxDepth = max;
        return this;
    }

    /**
     * Collapses the depth range to its minimum.
     *
     * @return {@code this}
     */
    public ViewPortArea toMinDepth() {
        maxDepth = minDepth;
        return this;
    }

    /**
     * Collapses the depth range to its maximum.
     *
     * @return {@code this}
     */
    public ViewPortArea toMaxDepth() {
        minDepth = maxDepth;
        return this;
    }

    /**
     * Sets the width.
     *
     * @param width width
     * @return this
     */
    public ViewPortArea setWidth(float width) {
        this.width = width;
        return this;
    }

    /**
     * Sets the height.
     *
     * @param height height
     * @return this
     */
    public ViewPortArea setHeight(float height) {
        this.height = height;
        return this;
    }

    /**
     * Sets the left.
     *
     * @param left left
     * @return this
     */
    public ViewPortArea setLeft(float left) {
        this.left = left;
        return this;
    }

    /**
     * Sets the right.
     *
     * @param right right
     * @return this
     */
    public ViewPortArea setRight(float right) {
        this.right = right;
        return this;
    }

    /**
     * Sets the top.
     *
     * @param top top
     * @return this
     */
    public ViewPortArea setTop(float top) {
        this.top = top;
        return this;
    }

    /**
     * Sets the bottom.
     *
     * @param bottom bottom
     * @return this
     */
    public ViewPortArea setBottom(float bottom) {
        this.bottom = bottom;
        return this;
    }

    /**
     * Sets the min depth.
     *
     * @param minDepth min depth
     * @return this
     */
    public ViewPortArea setMinDepth(float minDepth) {
        this.minDepth = minDepth;
        return this;
    }

    /**
     * Sets the max depth.
     *
     * @param maxDepth max depth
     * @return this
     */
    public ViewPortArea setMaxDepth(float maxDepth) {
        this.maxDepth = maxDepth;
        return this;
    }

    /**
     * Returns the width.
     *
     * @return width
     */
    public float getWidth() {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return height
     */
    public float getHeight() {
        return height;
    }

    /**
     * Returns the left.
     *
     * @return left
     */
    public float getLeft() {
        return left;
    }

    /**
     * Returns the right.
     *
     * @return right
     */
    public float getRight() {
        return right;
    }

    /**
     * Returns the top.
     *
     * @return top
     */
    public float getTop() {
        return top;
    }

    /**
     * Returns the bottom.
     *
     * @return bottom
     */
    public float getBottom() {
        return bottom;
    }

    /**
     * Returns the min depth.
     *
     * @return min depth
     */
    public float getMinDepth() {
        return minDepth;
    }

    /**
     * Returns the max depth.
     *
     * @return max depth
     */
    public float getMaxDepth() {
        return maxDepth;
    }

    /**
     * Returns the left edge in pixels.
     *
     * @return x in pixels
     */
    public float getViewX() {
        return width * left;
    }

    /**
     * Returns the top edge in pixels.
     *
     * @return y in pixels
     */
    public float getViewY() {
        return height * top;
    }

    /**
     * Returns the width in pixels.
     *
     * @return width in pixels
     */
    public float getViewWidth() {
        return width * (right - left);
    }

    /**
     * Returns the height in pixels.
     *
     * @return height in pixels
     */
    public float getViewHeight() {
        return height * (bottom - top);
    }

}
