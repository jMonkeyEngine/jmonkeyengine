package com.jme3.image;

import com.jme3.export.*;
import com.jme3.formats.EnumInterpreter;

import java.io.IOException;

/**
 * Remapping of the color components an image view returns.
 */
public class ColorSwizzle implements Savable {

    /**
     * Source of a swizzled component.
     */
    public enum Component {

        /** Red component. */
        R,
        /** Green component. */
        G,
        /** Blue component. */
        B,
        /** Alpha component. */
        A,
        /** Constant zero. */
        Zero,
        /** Constant one. */
        One,
        /** The component itself. */
        Identity;

        /**
         * Returns the graphics API value of this component.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getColorSwizzleEnum(this);
        }

    }

    /** Swizzle leaving every component as it is. Must not be modified. */
    public static final ColorSwizzle NORMAL = new ColorSwizzle();

    /** Sources of the red, green, blue and alpha components. */
    public Component r, g, b, a;

    /**
     * Creates a color swizzle.
     */
    public ColorSwizzle() {
        this(Component.R, Component.G, Component.B, Component.A);
    }

    /**
     * Creates a color swizzle.
     *
     * @param r red component
     * @param g green component
     * @param b blue component
     * @param a alpha component
     */
    public ColorSwizzle(Component r, Component g, Component b, Component a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    /**
     * Creates a copy of a swizzle.
     *
     * @param c swizzle to copy
     */
    public ColorSwizzle(ColorSwizzle c) {
        r = c.r;
        g = c.g;
        b = c.b;
        a = c.a;
    }

    /**
     * Sets the source of each component.
     *
     * @param r source of red
     * @param g source of green
     * @param b source of blue
     * @param a source of alpha
     * @return {@code this}
     */
    public ColorSwizzle set(Component r, Component g, Component b, Component a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    /**
     * Copies another swizzle.
     *
     * @param c swizzle to copy
     * @return {@code this}
     */
    public ColorSwizzle set(ColorSwizzle c) {
        r = c.r;
        g = c.g;
        b = c.b;
        a = c.a;
        return this;
    }

    /**
     * Returns {@code r}.
     *
     * @return r
     */
    public Component getR() {
        return r;
    }

    /**
     * Returns {@code g}.
     *
     * @return g
     */
    public Component getG() {
        return g;
    }

    /**
     * Returns {@code b}.
     *
     * @return b
     */
    public Component getB() {
        return b;
    }

    /**
     * Returns {@code a}.
     *
     * @return a
     */
    public Component getA() {
        return a;
    }

    @Override
    public void write(JmeExporter ex) throws IOException {
        OutputCapsule out = ex.getCapsule(this);
        out.write(r, "r", Component.R);
        out.write(g, "g", Component.G);
        out.write(b, "b", Component.B);
        out.write(a, "a", Component.A);
    }

    @Override
    public void read(JmeImporter im) throws IOException {
        InputCapsule in = im.getCapsule(this);
        r = in.readEnum("r", Component.class, Component.R);
        g = in.readEnum("g", Component.class, Component.G);
        b = in.readEnum("b", Component.class, Component.B);
        a = in.readEnum("a", Component.class, Component.A);
    }
}
