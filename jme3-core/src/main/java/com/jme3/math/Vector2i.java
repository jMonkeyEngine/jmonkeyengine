package com.jme3.math;

import com.jme3.export.*;

import java.io.IOException;

/**
 * Vector with 2 integer components. The integer equivalent of {@link Vector2f}.
 * Division truncates toward zero, as Java integer division does.
 *
 * @see Vector3i
 * @see Vector4i
 */
public final class Vector2i implements Savable, Cloneable, java.io.Serializable {

    static final long serialVersionUID = 1;

    /**
     * Shared instance of the all-zero vector (0,0). Do not modify!
     */
    public static final Vector2i ZERO = new Vector2i(0, 0);
    /**
     * Shared instance of the +X direction (1,0). Do not modify!
     */
    public static final Vector2i UNIT_X = new Vector2i(1, 0);
    /**
     * Shared instance of the +Y direction (0,1). Do not modify!
     */
    public static final Vector2i UNIT_Y = new Vector2i(0, 1);
    /**
     * Shared instance of the all-ones vector (1,1). Do not modify!
     */
    public static final Vector2i UNIT_XY = new Vector2i(1, 1);

    public int x, y;

    /**
     * Creates the zero vector.
     */
    public Vector2i() {}

    /**
     * Creates a vector2 i.
     *
     * @param x x component
     * @param y y component
     */
    public Vector2i(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public Vector2i(Vector2i v) {
        set(v);
    }

    public Vector2i set(int x, int y) {
        this.x = x;
        this.y = y;
        return this;
    }

    public Vector2i set(Vector2i v) {
        x = v.x;
        y = v.y;
        return this;
    }

    public Vector2i add(Vector2i v) {
        return new Vector2i(x + v.x, y + v.y);
    }

    /**
     * @param v vector to add
     * @param result vector to store the sum in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector2i add(Vector2i v, Vector2i result) {
        return result.set(x + v.x, y + v.y);
    }

    public Vector2i add(int x, int y) {
        return new Vector2i(this.x + x, this.y + y);
    }

    public Vector2i addLocal(Vector2i v) {
        return set(x + v.x, y + v.y);
    }

    public Vector2i addLocal(int x, int y) {
        return set(this.x + x, this.y + y);
    }

    public Vector2i subtract(Vector2i v) {
        return new Vector2i(x - v.x, y - v.y);
    }

    /**
     * @param v vector to subtract
     * @param result vector to store the difference in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector2i subtract(Vector2i v, Vector2i result) {
        return result.set(x - v.x, y - v.y);
    }

    public Vector2i subtract(int x, int y) {
        return new Vector2i(this.x - x, this.y - y);
    }

    public Vector2i subtractLocal(Vector2i v) {
        return set(x - v.x, y - v.y);
    }

    public Vector2i subtractLocal(int x, int y) {
        return set(this.x - x, this.y - y);
    }

    public Vector2i mult(int scalar) {
        return new Vector2i(x * scalar, y * scalar);
    }

    public Vector2i mult(Vector2i v) {
        return new Vector2i(x * v.x, y * v.y);
    }

    public Vector2i multLocal(int scalar) {
        return set(x * scalar, y * scalar);
    }

    public Vector2i multLocal(Vector2i v) {
        return set(x * v.x, y * v.y);
    }

    public Vector2i divide(int scalar) {
        return new Vector2i(x / scalar, y / scalar);
    }

    public Vector2i divide(Vector2i v) {
        return new Vector2i(x / v.x, y / v.y);
    }

    public Vector2i divideLocal(int scalar) {
        return set(x / scalar, y / scalar);
    }

    public Vector2i divideLocal(Vector2i v) {
        return set(x / v.x, y / v.y);
    }

    public Vector2i negate() {
        return new Vector2i(-x, -y);
    }

    public Vector2i negateLocal() {
        return set(-x, -y);
    }

    public Vector2i abs() {
        return new Vector2i(Math.abs(x), Math.abs(y));
    }

    public Vector2i absLocal() {
        return set(Math.abs(x), Math.abs(y));
    }

    /**
     * Sets each component to the larger of it and the matching component of {@code other}.
     *
     * @param other other vector
     * @return this vector
     */
    public Vector2i maxLocal(Vector2i other) {
        return set(Math.max(x, other.x), Math.max(y, other.y));
    }

    /**
     * Sets each component to the smaller of it and the matching component of {@code other}.
     *
     * @param other other vector
     * @return this vector
     */
    public Vector2i minLocal(Vector2i other) {
        return set(Math.min(x, other.x), Math.min(y, other.y));
    }

    public Vector2i zero() {
        return set(0, 0);
    }

    /**
     * Computes the z component of the cross product of this vector and {@code v} as if both
     * had a z component of zero.
     *
     * @param v other vector
     * @return determinant of this vector and {@code v}
     */
    public int determinant(Vector2i v) {
        return x * v.y - y * v.x;
    }

    /**
     * Computes the dot product as a long, so it cannot overflow.
     *
     * @param v other vector
     * @return dot product
     */
    public int dot(Vector2i v) {
        return x * v.x + y * v.y;
    }

    public int lengthSquared() {
        return dot(this);
    }

    public float length() {
        return FastMath.sqrt(lengthSquared());
    }

    public int distanceSquared(Vector2i v) {
        int dx = x - v.x, dy = y - v.y;
        return dx * dx + dy * dy;
    }

    public float distance(Vector2i v) {
        return FastMath.sqrt(distanceSquared(v));
    }

    /**
     * @param z z component of the result
     * @param store vector to store the result in, or null to create a new one
     * @return {@code store}
     */
    public Vector3i toVector3i(int z, Vector3i store) {
        if (store == null) {
            store = new Vector3i();
        }
        return store.set(x, y, z);
    }

    /**
     * @param z z component of the result
     * @return new vector
     * @deprecated use {@link #toVector3i(int, Vector3i)}
     */
    @Deprecated
    public IntVector toVector3(int z) {
        return new IntVector(x, y, z);
    }

    /**
     * @param store vector to store the result in, or null to create a new one
     * @return {@code store}
     */
    public Vector2f toVector2f(Vector2f store) {
        if (store == null) {
            store = new Vector2f();
        }
        return store.set(x, y);
    }

    /**
     * @param store array of at least 2 elements to store the components in, or null
     * to create a new one
     * @return {@code store}
     */
    public int[] toArray(int[] store) {
        if (store == null) {
            store = new int[2];
        }
        store[0] = x;
        store[1] = y;
        return store;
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
     * Sets {@code x}.
     *
     * @param x new value
     * @return this
     */
    public Vector2i setX(int x) {
        this.x = x;
        return this;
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
     * Sets {@code y}.
     *
     * @param y new value
     * @return this
     */
    public Vector2i setY(int y) {
        this.y = y;
        return this;
    }

    /**
     * @param index 0 or 1
     * @return x or y
     * @throws IllegalArgumentException if {@code index} is not 0 or 1
     */
    public int get(int index) {
        switch (index) {
            case 0: return x;
            case 1: return y;
        }
        throw new IllegalArgumentException("index must be either 0 or 1");
    }

    /**
     * @param index 0 or 1
     * @param value new value of x or y
     * @throws IllegalArgumentException if {@code index} is not 0 or 1
     */
    public void setByIndex(int index, int value) {
        switch (index) {
            case 0: x = value; return;
            case 1: y = value; return;
        }
        throw new IllegalArgumentException("index must be either 0 or 1");
    }

    @Override
    public Vector2i clone() {
        try {
            return (Vector2i)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vector2i)) return false;
        Vector2i v = (Vector2i)o;
        return x == v.x && y == v.y;
    }

    @Override
    public int hashCode() {
        int hash = 37;
        hash = 37 * hash + x;
        hash = 37 * hash + y;
        return hash;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ")";
    }

    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(x, "x", 0);
        capsule.write(y, "y", 0);
    }

    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);
        x = capsule.readInt("x", 0);
        y = capsule.readInt("y", 0);
    }

}
