package com.jme3.math;

import com.jme3.export.*;

import java.io.IOException;

/**
 * Color with 8-bit red, green, blue, and alpha components, each from 0 to 255. Uses a quarter
 * of the memory of a {@link ColorRGBA}, so it suits per-vertex data that does not need more
 * precision. In buffers, the components are stored as four consecutive bytes in RGBA order.
 *
 * @see ColorRGBA
 */
public final class ColorRGBA8 implements Savable, Cloneable, java.io.Serializable {

    static final long serialVersionUID = 1;

    private byte r, g, b, a;

    /**
     * Creates opaque white.
     */
    public ColorRGBA8() {
        this(255, 255, 255, 255);
    }

    /**
     * Creates a color from 8-bit components.
     *
     * @param r red component, from 0 to 255
     * @param g green component, from 0 to 255
     * @param b blue component, from 0 to 255
     * @param a alpha component, from 0 to 255
     */
    public ColorRGBA8(int r, int g, int b, int a) {
        set(r, g, b, a);
    }

    /**
     * Creates a copy of a color.
     *
     * @param color color to copy
     */
    public ColorRGBA8(ColorRGBA8 color) {
        set(color);
    }

    /**
     * Creates a color by converting a floating point color.
     *
     * @param color color to convert, with components clamped to [0, 1]
     */
    public ColorRGBA8(ColorRGBA color) {
        set(color);
    }

    /**
     * Sets the components. Each is masked to its lowest 8 bits.
     *
     * @param r red component, from 0 to 255
     * @param g green component, from 0 to 255
     * @param b blue component, from 0 to 255
     * @param a alpha component, from 0 to 255
     * @return this color
     */
    public ColorRGBA8 set(int r, int g, int b, int a) {
        this.r = (byte)r;
        this.g = (byte)g;
        this.b = (byte)b;
        this.a = (byte)a;
        return this;
    }

    /**
     * Copies the components of another color.
     *
     * @param color color to copy
     * @return {@code this}
     */
    public ColorRGBA8 set(ColorRGBA8 color) {
        r = color.r;
        g = color.g;
        b = color.b;
        a = color.a;
        return this;
    }

    /**
     * Sets this color from a float color. Components are clamped to [0, 1] and rounded to
     * the nearest 8-bit value.
     *
     * @param color color to convert
     * @return this color
     */
    public ColorRGBA8 set(ColorRGBA color) {
        return set(toByte(color.r), toByte(color.g), toByte(color.b), toByte(color.a));
    }

    /**
     * Returns the red component.
     *
     * @return red, from 0 to 255
     */
    public int getRed() {
        return r & 0xFF;
    }

    /**
     * Returns the green component.
     *
     * @return green, from 0 to 255
     */
    public int getGreen() {
        return g & 0xFF;
    }

    /**
     * Returns the blue component.
     *
     * @return blue, from 0 to 255
     */
    public int getBlue() {
        return b & 0xFF;
    }

    /**
     * Returns the alpha component.
     *
     * @return alpha, from 0 to 255
     */
    public int getAlpha() {
        return a & 0xFF;
    }

    /**
     * Sets the red component.
     *
     * @param r red, from 0 to 255
     * @return {@code this}
     */
    public ColorRGBA8 setRed(int r) {
        this.r = (byte)r;
        return this;
    }

    /**
     * Sets the green component.
     *
     * @param g green, from 0 to 255
     * @return {@code this}
     */
    public ColorRGBA8 setGreen(int g) {
        this.g = (byte)g;
        return this;
    }

    /**
     * Sets the blue component.
     *
     * @param b blue, from 0 to 255
     * @return {@code this}
     */
    public ColorRGBA8 setBlue(int b) {
        this.b = (byte)b;
        return this;
    }

    /**
     * Sets the alpha component.
     *
     * @param a alpha, from 0 to 255
     * @return {@code this}
     */
    public ColorRGBA8 setAlpha(int a) {
        this.a = (byte)a;
        return this;
    }

    /**
     * Sets alpha from a float, clamped to [0, 1] and rounded to the nearest 8-bit value.
     *
     * @param alpha alpha, from 0 to 1
     * @return this color
     */
    public ColorRGBA8 setAlpha(float alpha) {
        return setAlpha(toByte(alpha));
    }

    /**
     * Packs this color into an int with red in the most significant byte, as
     * {@link ColorRGBA#asIntRGBA()} does.
     *
     * @return packed color
     */
    public int asIntRGBA() {
        return (getRed() << 24) | (getGreen() << 16) | (getBlue() << 8) | getAlpha();
    }

    /**
     * Sets this color from an int with red in the most significant byte, as produced by
     * {@link #asIntRGBA()}.
     *
     * @param color packed color
     * @return this color
     */
    public ColorRGBA8 fromIntRGBA(int color) {
        return set(color >>> 24, color >>> 16, color >>> 8, color);
    }

    /**
     * Converts this color to a float color.
     *
     * @param store color to store the result in, or null to create a new one
     * @return {@code store}
     */
    public ColorRGBA toColorRGBA(ColorRGBA store) {
        if (store == null) {
            store = new ColorRGBA();
        }
        return store.set(getRed() / 255f, getGreen() / 255f, getBlue() / 255f, getAlpha() / 255f);
    }

    private static int toByte(float component) {
        return Math.round(FastMath.clamp(component, 0f, 1f) * 255f);
    }

    @Override
    public ColorRGBA8 clone() {
        try {
            return (ColorRGBA8)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColorRGBA8)) return false;
        ColorRGBA8 c = (ColorRGBA8)o;
        return r == c.r && g == c.g && b == c.b && a == c.a;
    }

    @Override
    public int hashCode() {
        return asIntRGBA();
    }

    @Override
    public String toString() {
        return "Color8[" + getRed() + ", " + getGreen() + ", " + getBlue() + ", " + getAlpha() + "]";
    }

    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(asIntRGBA(), "rgba", 0xFFFFFFFF);
    }

    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);
        fromIntRGBA(capsule.readInt("rgba", 0xFFFFFFFF));
    }

}
