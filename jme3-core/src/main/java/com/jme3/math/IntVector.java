package com.jme3.math;

import com.jme3.export.*;

import java.io.IOException;

/**
 * Mutable vector of three ints.
 */
public final class IntVector implements Savable {

    /** Zero vector. Must not be modified. */
    public static final IntVector ZERO = new IntVector();
    /** Unit vector along x. Must not be modified. */
    public static final IntVector UNIT_X = new IntVector(1, 0, 0);
    /** Unit vector along y. Must not be modified. */
    public static final IntVector UNIT_Y = new IntVector(0, 1, 0);
    /** Unit vector along z. Must not be modified. */
    public static final IntVector UNIT_Z = new IntVector(0, 0, 1);
    /** Vector (1, 1, 0). Must not be modified. */
    public static final IntVector UNIT_XY = new IntVector(1, 1, 0);
    /** Vector (1, 1, 1). Must not be modified. */
    public static final IntVector UNIT_XYZ = new IntVector(1, 1, 1);
    /** Vector with every component at {@link Integer#MAX_VALUE}. Must not be modified. */
    public static final IntVector MAX = new IntVector(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);

    /** Components. */
    public int x, y, z;

    /**
     * Creates an int vector.
     */
    public IntVector() {}

    /**
     * Creates an int vector.
     *
     * @param x x component
     * @param y y component
     */
    public IntVector(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Creates an int vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     */
    public IntVector(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Creates a copy of a vector.
     *
     * @param v vector to copy
     */
    public IntVector(IntVector v) {
        this.x = v.x;
        this.y = v.y;
        this.z = v.z;
    }

    /**
     * Sets the components.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return {@code this}
     */
    public IntVector set(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    /**
     * Sets the components.
     *
     * @param x x component
     * @param y y component
     * @return {@code this}
     */
    public IntVector set(int x, int y) {
        this.x = x;
        this.y = y;
        return this;
    }

    /**
     * Sets the components.
     *
     * @param v v component
     * @return {@code this}
     */
    public IntVector set(IntVector v) {
        this.x = v.x;
        this.y = v.y;
        this.z = v.z;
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
     * Returns {@code z}.
     *
     * @return z
     */
    public int getZ() {
        return z;
    }

    @Override
    public void write(JmeExporter ex) throws IOException {
        OutputCapsule out = ex.getCapsule(this);
        out.write(x, "x", 0);
        out.write(y, "y", 0);
        out.write(z, "z", 0);
    }

    @Override
    public void read(JmeImporter im) throws IOException {
        InputCapsule in = im.getCapsule(this);
        x = in.readInt("x", 0);
        y = in.readInt("y", 0);
        z = in.readInt("z", 0);
    }

}
