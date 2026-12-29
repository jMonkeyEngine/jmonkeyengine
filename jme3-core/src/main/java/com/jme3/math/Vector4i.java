package com.jme3.math;

import com.jme3.export.*;

import java.io.IOException;

/**
 * Vector with 4 integer components. The integer equivalent of {@link Vector4f}.
 * Division truncates toward zero, as Java integer division does.
 *
 * @see Vector2i
 * @see Vector3i
 */
public final class Vector4i implements Savable, Cloneable, java.io.Serializable {

    static final long serialVersionUID = 1;

    /**
     * Shared instance of the all-zero vector (0,0,0,0). Do not modify!
     */
    public static final Vector4i ZERO = new Vector4i(0, 0, 0, 0);
    /**
     * Shared instance of the +X direction (1,0,0,0). Do not modify!
     */
    public static final Vector4i UNIT_X = new Vector4i(1, 0, 0, 0);
    /**
     * Shared instance of the +Y direction (0,1,0,0). Do not modify!
     */
    public static final Vector4i UNIT_Y = new Vector4i(0, 1, 0, 0);
    /**
     * Shared instance of the +Z direction (0,0,1,0). Do not modify!
     */
    public static final Vector4i UNIT_Z = new Vector4i(0, 0, 1, 0);
    /**
     * Shared instance of the +W direction (0,0,0,1). Do not modify!
     */
    public static final Vector4i UNIT_W = new Vector4i(0, 0, 0, 1);
    /**
     * Shared instance of the all-ones vector (1,1,1,1). Do not modify!
     */
    public static final Vector4i UNIT_XYZW = new Vector4i(1, 1, 1, 1);

    /** Components. */
    public int x, y, z, w;

    /**
     * Creates the zero vector.
     */
    public Vector4i() {}

    /**
     * Creates a vector4 i.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     */
    public Vector4i(int x, int y, int z, int w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    /**
     * Creates a copy of a vector.
     *
     * @param v vector to copy
     */
    public Vector4i(Vector4i v) {
        set(v);
    }

    /**
     * Sets the components.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     * @return {@code this}
     */
    public Vector4i set(int x, int y, int z, int w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    /**
     * Sets the components.
     *
     * @param v v component
     * @return {@code this}
     */
    public Vector4i set(Vector4i v) {
        x = v.x;
        y = v.y;
        z = v.z;
        w = v.w;
        return this;
    }

    /**
     * Adds another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the sum
     */
    public Vector4i add(Vector4i v) {
        return new Vector4i(x + v.x, y + v.y, z + v.z, w + v.w);
    }

    /**
     * Adds another vector, storing the sum in {@code result}.
     *
     * @param v vector to add
     * @param result vector to store the sum in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector4i add(Vector4i v, Vector4i result) {
        return result.set(x + v.x, y + v.y, z + v.z, w + v.w);
    }

    /**
     * Adds the given components, storing the result in a new vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     * @return the sum
     */
    public Vector4i add(int x, int y, int z, int w) {
        return new Vector4i(this.x + x, this.y + y, this.z + z, this.w + w);
    }

    /**
     * Adds another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector4i addLocal(Vector4i v) {
        return set(x + v.x, y + v.y, z + v.z, w + v.w);
    }

    /**
     * Adds the given components, storing the result in this vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     * @return {@code this}
     */
    public Vector4i addLocal(int x, int y, int z, int w) {
        return set(this.x + x, this.y + y, this.z + z, this.w + w);
    }

    /**
     * Subtracts another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the difference
     */
    public Vector4i subtract(Vector4i v) {
        return new Vector4i(x - v.x, y - v.y, z - v.z, w - v.w);
    }

    /**
     * Subtracts another vector, storing the difference in {@code result}.
     *
     * @param v vector to subtract
     * @param result vector to store the difference in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector4i subtract(Vector4i v, Vector4i result) {
        return result.set(x - v.x, y - v.y, z - v.z, w - v.w);
    }

    /**
     * Subtracts the given components, storing the result in a new vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     * @return the difference
     */
    public Vector4i subtract(int x, int y, int z, int w) {
        return new Vector4i(this.x - x, this.y - y, this.z - z, this.w - w);
    }

    /**
     * Subtracts another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector4i subtractLocal(Vector4i v) {
        return set(x - v.x, y - v.y, z - v.z, w - v.w);
    }

    /**
     * Subtracts the given components, storing the result in this vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @param w w component
     * @return {@code this}
     */
    public Vector4i subtractLocal(int x, int y, int z, int w) {
        return set(this.x - x, this.y - y, this.z - z, this.w - w);
    }

    /**
     * Multiplies by a scalar, storing the result in a new vector.
     *
     * @param scalar scalar
     * @return the product
     */
    public Vector4i mult(int scalar) {
        return new Vector4i(x * scalar, y * scalar, z * scalar, w * scalar);
    }

    /**
     * Multiplies by another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the product
     */
    public Vector4i mult(Vector4i v) {
        return new Vector4i(x * v.x, y * v.y, z * v.z, w * v.w);
    }

    /**
     * Multiplies by a scalar, storing the result in this vector.
     *
     * @param scalar scalar
     * @return {@code this}
     */
    public Vector4i multLocal(int scalar) {
        return set(x * scalar, y * scalar, z * scalar, w * scalar);
    }

    /**
     * Multiplies by another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector4i multLocal(Vector4i v) {
        return set(x * v.x, y * v.y, z * v.z, w * v.w);
    }

    /**
     * Divides by a scalar, storing the result in a new vector.
     *
     * @param scalar scalar
     * @return the quotient
     */
    public Vector4i divide(int scalar) {
        return new Vector4i(x / scalar, y / scalar, z / scalar, w / scalar);
    }

    /**
     * Divides by another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the quotient
     */
    public Vector4i divide(Vector4i v) {
        return new Vector4i(x / v.x, y / v.y, z / v.z, w / v.w);
    }

    /**
     * Divides by a scalar, storing the result in this vector.
     *
     * @param scalar scalar
     * @return {@code this}
     */
    public Vector4i divideLocal(int scalar) {
        return set(x / scalar, y / scalar, z / scalar, w / scalar);
    }

    /**
     * Divides by another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector4i divideLocal(Vector4i v) {
        return set(x / v.x, y / v.y, z / v.z, w / v.w);
    }

    /**
     * Negates each component, storing the result in a new vector.
     *
     * @return the result
     */
    public Vector4i negate() {
        return new Vector4i(-x, -y, -z, -w);
    }

    /**
     * Negates each component, storing the result in this vector.
     *
     * @return {@code this}
     */
    public Vector4i negateLocal() {
        return set(-x, -y, -z, -w);
    }

    /**
     * Takes the absolute value of each component, storing the result in a new vector.
     *
     * @return the result
     */
    public Vector4i abs() {
        return new Vector4i(Math.abs(x), Math.abs(y), Math.abs(z), Math.abs(w));
    }

    /**
     * Takes the absolute value of each component, storing the result in this vector.
     *
     * @return {@code this}
     */
    public Vector4i absLocal() {
        return set(Math.abs(x), Math.abs(y), Math.abs(z), Math.abs(w));
    }

    /**
     * Sets each component to the larger of it and the matching component of {@code other}.
     *
     * @param other other vector
     * @return this vector
     */
    public Vector4i maxLocal(Vector4i other) {
        return set(Math.max(x, other.x), Math.max(y, other.y), Math.max(z, other.z), Math.max(w, other.w));
    }

    /**
     * Sets each component to the smaller of it and the matching component of {@code other}.
     *
     * @param other other vector
     * @return this vector
     */
    public Vector4i minLocal(Vector4i other) {
        return set(Math.min(x, other.x), Math.min(y, other.y), Math.min(z, other.z), Math.min(w, other.w));
    }

    /**
     * Sets every component to zero.
     *
     * @return {@code this}
     */
    public Vector4i zero() {
        return set(0, 0, 0, 0);
    }

    /**
     * Computes the dot product as a long, so it cannot overflow.
     *
     * @param v other vector
     * @return dot product
     */
    public long dot(Vector4i v) {
        return (long)x * v.x + (long)y * v.y + (long)z * v.z + (long)w * v.w;
    }

    /**
     * Returns the squared length.
     *
     * @return squared length
     */
    public long lengthSquared() {
        return dot(this);
    }

    /**
     * Returns the length.
     *
     * @return length
     */
    public float length() {
        return (float)Math.sqrt(lengthSquared());
    }

    /**
     * Returns the squared distance to another vector.
     *
     * @param v other vector
     * @return squared distance
     */
    public long distanceSquared(Vector4i v) {
        long dx = (long)x - v.x, dy = (long)y - v.y, dz = (long)z - v.z, dw = (long)w - v.w;
        return dx * dx + dy * dy + dz * dz + dw * dw;
    }

    /**
     * Returns the distance to another vector.
     *
     * @param v other vector
     * @return distance
     */
    public float distance(Vector4i v) {
        return (float)Math.sqrt(distanceSquared(v));
    }

    /**
     * Converts to a {@link Vector4f}.
     *
     * @param store vector to store the result in, or null to create a new one
     * @return {@code store}
     */
    public Vector4f toVector4f(Vector4f store) {
        if (store == null) {
            store = new Vector4f();
        }
        return store.set(x, y, z, w);
    }

    /**
     * Copies the components into an array.
     *
     * @param store array of at least 4 elements to store the components in, or null
     * to create a new one
     * @return {@code store}
     */
    public int[] toArray(int[] store) {
        if (store == null) {
            store = new int[4];
        }
        store[0] = x;
        store[1] = y;
        store[2] = z;
        store[3] = w;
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
    public Vector4i setX(int x) {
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
    public Vector4i setY(int y) {
        this.y = y;
        return this;
    }

    /**
     * Returns {@code z}.
     *
     * @return z
     */
    public int getZ() {
        return z;
    }

    /**
     * Sets {@code z}.
     *
     * @param z new value
     * @return this
     */
    public Vector4i setZ(int z) {
        this.z = z;
        return this;
    }

    /**
     * Returns {@code w}.
     *
     * @return w
     */
    public int getW() {
        return w;
    }

    /**
     * Sets {@code w}.
     *
     * @param w new value
     * @return this
     */
    public Vector4i setW(int w) {
        this.w = w;
        return this;
    }

    /**
     * Returns a component by index.
     *
     * @param index 0, 1, 2, or 3
     * @return x, y, z, or w
     * @throws IllegalArgumentException if {@code index} is not 0, 1, 2, or 3
     */
    public int get(int index) {
        switch (index) {
            case 0: return x;
            case 1: return y;
            case 2: return z;
            case 3: return w;
        }
        throw new IllegalArgumentException("index must be either 0, 1, 2 or 3");
    }

    /**
     * Sets a component by index.
     *
     * @param index 0, 1, 2, or 3
     * @param value new value of x, y, z, or w
     * @throws IllegalArgumentException if {@code index} is not 0, 1, 2, or 3
     */
    public void set(int index, int value) {
        switch (index) {
            case 0: x = value; return;
            case 1: y = value; return;
            case 2: z = value; return;
            case 3: w = value; return;
        }
        throw new IllegalArgumentException("index must be either 0, 1, 2 or 3");
    }

    @Override
    public Vector4i clone() {
        try {
            return (Vector4i)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vector4i)) return false;
        Vector4i v = (Vector4i)o;
        return x == v.x && y == v.y && z == v.z && w == v.w;
    }

    @Override
    public int hashCode() {
        int hash = 37;
        hash = 37 * hash + x;
        hash = 37 * hash + y;
        hash = 37 * hash + z;
        hash = 37 * hash + w;
        return hash;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ", " + w + ")";
    }

    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(x, "x", 0);
        capsule.write(y, "y", 0);
        capsule.write(z, "z", 0);
        capsule.write(w, "w", 0);
    }

    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);
        x = capsule.readInt("x", 0);
        y = capsule.readInt("y", 0);
        z = capsule.readInt("z", 0);
        w = capsule.readInt("w", 0);
    }

}
