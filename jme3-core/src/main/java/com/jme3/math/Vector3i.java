package com.jme3.math;

import com.jme3.export.*;

import java.io.IOException;

/**
 * Vector with 3 integer components. The integer equivalent of {@link Vector3f}.
 * Division truncates toward zero, as Java integer division does.
 *
 * @see Vector2i
 * @see Vector4i
 */
public final class Vector3i implements Savable, Cloneable, java.io.Serializable {

    static final long serialVersionUID = 1;

    /**
     * Shared instance of the all-zero vector (0,0,0). Do not modify!
     */
    public static final Vector3i ZERO = new Vector3i(0, 0, 0);
    /**
     * Shared instance of the +X direction (1,0,0). Do not modify!
     */
    public static final Vector3i UNIT_X = new Vector3i(1, 0, 0);
    /**
     * Shared instance of the +Y direction (0,1,0). Do not modify!
     */
    public static final Vector3i UNIT_Y = new Vector3i(0, 1, 0);
    /**
     * Shared instance of the +Z direction (0,0,1). Do not modify!
     */
    public static final Vector3i UNIT_Z = new Vector3i(0, 0, 1);
    /**
     * Shared instance of the all-ones vector (1,1,1). Do not modify!
     */
    public static final Vector3i UNIT_XYZ = new Vector3i(1, 1, 1);

    /** Components. */
    public int x, y, z;

    /**
     * Creates the zero vector.
     */
    public Vector3i() {}

    /**
     * Creates a vector3 i.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     */
    public Vector3i(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Creates a copy of a vector.
     *
     * @param v vector to copy
     */
    public Vector3i(Vector3i v) {
        set(v);
    }

    /**
     * Sets the components.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return {@code this}
     */
    public Vector3i set(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    /**
     * Sets the components.
     *
     * @param v v component
     * @return {@code this}
     */
    public Vector3i set(Vector3i v) {
        x = v.x;
        y = v.y;
        z = v.z;
        return this;
    }

    /**
     * Adds another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the sum
     */
    public Vector3i add(Vector3i v) {
        return new Vector3i(x + v.x, y + v.y, z + v.z);
    }

    /**
     * Adds another vector, storing the sum in {@code result}.
     *
     * @param v vector to add
     * @param result vector to store the sum in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector3i add(Vector3i v, Vector3i result) {
        return result.set(x + v.x, y + v.y, z + v.z);
    }

    /**
     * Adds the given components, storing the result in a new vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return the sum
     */
    public Vector3i add(int x, int y, int z) {
        return new Vector3i(this.x + x, this.y + y, this.z + z);
    }

    /**
     * Adds another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector3i addLocal(Vector3i v) {
        return set(x + v.x, y + v.y, z + v.z);
    }

    /**
     * Adds the given components, storing the result in this vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return {@code this}
     */
    public Vector3i addLocal(int x, int y, int z) {
        return set(this.x + x, this.y + y, this.z + z);
    }

    /**
     * Subtracts another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the difference
     */
    public Vector3i subtract(Vector3i v) {
        return new Vector3i(x - v.x, y - v.y, z - v.z);
    }

    /**
     * Subtracts another vector, storing the difference in {@code result}.
     *
     * @param v vector to subtract
     * @param result vector to store the difference in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector3i subtract(Vector3i v, Vector3i result) {
        return result.set(x - v.x, y - v.y, z - v.z);
    }

    /**
     * Subtracts the given components, storing the result in a new vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return the difference
     */
    public Vector3i subtract(int x, int y, int z) {
        return new Vector3i(this.x - x, this.y - y, this.z - z);
    }

    /**
     * Subtracts another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector3i subtractLocal(Vector3i v) {
        return set(x - v.x, y - v.y, z - v.z);
    }

    /**
     * Subtracts the given components, storing the result in this vector.
     *
     * @param x x component
     * @param y y component
     * @param z z component
     * @return {@code this}
     */
    public Vector3i subtractLocal(int x, int y, int z) {
        return set(this.x - x, this.y - y, this.z - z);
    }

    /**
     * Multiplies by a scalar, storing the result in a new vector.
     *
     * @param scalar scalar
     * @return the product
     */
    public Vector3i mult(int scalar) {
        return new Vector3i(x * scalar, y * scalar, z * scalar);
    }

    /**
     * Multiplies by another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the product
     */
    public Vector3i mult(Vector3i v) {
        return new Vector3i(x * v.x, y * v.y, z * v.z);
    }

    /**
     * Multiplies by a scalar, storing the result in this vector.
     *
     * @param scalar scalar
     * @return {@code this}
     */
    public Vector3i multLocal(int scalar) {
        return set(x * scalar, y * scalar, z * scalar);
    }

    /**
     * Multiplies by another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector3i multLocal(Vector3i v) {
        return set(x * v.x, y * v.y, z * v.z);
    }

    /**
     * Divides by a scalar, storing the result in a new vector.
     *
     * @param scalar scalar
     * @return the quotient
     */
    public Vector3i divide(int scalar) {
        return new Vector3i(x / scalar, y / scalar, z / scalar);
    }

    /**
     * Divides by another vector component-wise, storing the result in a new vector.
     *
     * @param v other vector
     * @return the quotient
     */
    public Vector3i divide(Vector3i v) {
        return new Vector3i(x / v.x, y / v.y, z / v.z);
    }

    /**
     * Divides by a scalar, storing the result in this vector.
     *
     * @param scalar scalar
     * @return {@code this}
     */
    public Vector3i divideLocal(int scalar) {
        return set(x / scalar, y / scalar, z / scalar);
    }

    /**
     * Divides by another vector component-wise, storing the result in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector3i divideLocal(Vector3i v) {
        return set(x / v.x, y / v.y, z / v.z);
    }

    /**
     * Negates each component, storing the result in a new vector.
     *
     * @return the result
     */
    public Vector3i negate() {
        return new Vector3i(-x, -y, -z);
    }

    /**
     * Negates each component, storing the result in this vector.
     *
     * @return {@code this}
     */
    public Vector3i negateLocal() {
        return set(-x, -y, -z);
    }

    /**
     * Takes the absolute value of each component, storing the result in a new vector.
     *
     * @return the result
     */
    public Vector3i abs() {
        return new Vector3i(Math.abs(x), Math.abs(y), Math.abs(z));
    }

    /**
     * Takes the absolute value of each component, storing the result in this vector.
     *
     * @return {@code this}
     */
    public Vector3i absLocal() {
        return set(Math.abs(x), Math.abs(y), Math.abs(z));
    }

    /**
     * Sets each component to the larger of it and the matching component of {@code other}.
     *
     * @param other other vector
     * @return this vector
     */
    public Vector3i maxLocal(Vector3i other) {
        return set(Math.max(x, other.x), Math.max(y, other.y), Math.max(z, other.z));
    }

    /**
     * Sets each component to the smaller of it and the matching component of {@code other}.
     *
     * @param other other vector
     * @return this vector
     */
    public Vector3i minLocal(Vector3i other) {
        return set(Math.min(x, other.x), Math.min(y, other.y), Math.min(z, other.z));
    }

    /**
     * Sets every component to zero.
     *
     * @return {@code this}
     */
    public Vector3i zero() {
        return set(0, 0, 0);
    }

    /**
     * Computes the cross product with another vector.
     *
     * @param v other vector
     * @return the cross product
     */
    public Vector3i cross(Vector3i v) {
        return cross(v, new Vector3i());
    }

    /**
     * Computes the cross product, storing it in {@code result}.
     *
     * @param v vector to cross with
     * @param result vector to store the cross product in (not null, may be this or {@code v})
     * @return {@code result}
     */
    public Vector3i cross(Vector3i v, Vector3i result) {
        return result.set(y * v.z - z * v.y, z * v.x - x * v.z, x * v.y - y * v.x);
    }

    /**
     * Computes the cross product with another vector, storing it in this vector.
     *
     * @param v other vector
     * @return {@code this}
     */
    public Vector3i crossLocal(Vector3i v) {
        return cross(v, this);
    }

    /**
     * Computes the dot product as a long, so it cannot overflow.
     *
     * @param v other vector
     * @return dot product
     */
    public long dot(Vector3i v) {
        return (long)x * v.x + (long)y * v.y + (long)z * v.z;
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
    public long distanceSquared(Vector3i v) {
        long dx = (long)x - v.x, dy = (long)y - v.y, dz = (long)z - v.z;
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Returns the distance to another vector.
     *
     * @param v other vector
     * @return distance
     */
    public float distance(Vector3i v) {
        return (float)Math.sqrt(distanceSquared(v));
    }

    /**
     * Converts to a {@link Vector3f}.
     *
     * @param store vector to store the result in, or null to create a new one
     * @return {@code store}
     */
    public Vector3f toVector3f(Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }
        return store.set(x, y, z);
    }

    /**
     * Copies the components into an array.
     *
     * @param store array of at least 3 elements to store the components in, or null
     * to create a new one
     * @return {@code store}
     */
    public int[] toArray(int[] store) {
        if (store == null) {
            store = new int[3];
        }
        store[0] = x;
        store[1] = y;
        store[2] = z;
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
    public Vector3i setX(int x) {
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
    public Vector3i setY(int y) {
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
    public Vector3i setZ(int z) {
        this.z = z;
        return this;
    }

    /**
     * Returns a component by index.
     *
     * @param index 0, 1, or 2
     * @return x, y, or z
     * @throws IllegalArgumentException if {@code index} is not 0, 1, or 2
     */
    public int get(int index) {
        switch (index) {
            case 0: return x;
            case 1: return y;
            case 2: return z;
        }
        throw new IllegalArgumentException("index must be either 0, 1 or 2");
    }

    /**
     * Sets a component by index.
     *
     * @param index 0, 1, or 2
     * @param value new value of x, y, or z
     * @throws IllegalArgumentException if {@code index} is not 0, 1, or 2
     */
    public void set(int index, int value) {
        switch (index) {
            case 0: x = value; return;
            case 1: y = value; return;
            case 2: z = value; return;
        }
        throw new IllegalArgumentException("index must be either 0, 1 or 2");
    }

    @Override
    public Vector3i clone() {
        try {
            return (Vector3i)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vector3i)) return false;
        Vector3i v = (Vector3i)o;
        return x == v.x && y == v.y && z == v.z;
    }

    @Override
    public int hashCode() {
        int hash = 37;
        hash = 37 * hash + x;
        hash = 37 * hash + y;
        hash = 37 * hash + z;
        return hash;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(x, "x", 0);
        capsule.write(y, "y", 0);
        capsule.write(z, "z", 0);
    }

    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);
        x = capsule.readInt("x", 0);
        y = capsule.readInt("y", 0);
        z = capsule.readInt("z", 0);
    }

}
