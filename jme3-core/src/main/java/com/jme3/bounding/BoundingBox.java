/*
 * Copyright (c) 2009-2024 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.bounding;

import com.jme3.collision.Collidable;
import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.collision.UnsupportedCollisionException;
import com.jme3.math.*;
import com.jme3.mesh.Mesh;
import com.jme3.util.TempVars;
import com.jme3.util.struct.FieldArray;
import com.jme3.util.struct.ValueField;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.nio.FloatBuffer;
import java.util.Objects;

/**
 * <code>BoundingBox</code> describes a bounding volume as an axis-aligned box.
 * <br>
 * Instances may be initialized by invoking the <code>containAABB</code> method.
 * <p>
 * Like the other {@link BoundingVolume bounding volumes}, a box keeps its own center, which
 * {@link #getCenter()} returns.
 *
 * @author Joshua Slack
 * @version $Id: BoundingBox.java,v 1.50 2007/09/22 16:46:35 irrisor Exp $
 */
public class BoundingBox implements BoundingVolume, Collidable {

    /** Offset of the center x in packed box data. */
    public static final int CENTER_X = 0;
    /** Offset of the center y in packed box data. */
    public static final int CENTER_Y = 1;
    /** Offset of the center z in packed box data. */
    public static final int CENTER_Z = 2;
    /** Offset of the x extent in packed box data. */
    public static final int EXTENT_X = 3;
    /** Offset of the y extent in packed box data. */
    public static final int EXTENT_Y = 4;
    /** Offset of the z extent in packed box data. */
    public static final int EXTENT_Z = 5;

    /**
     * the center of the box
     */
    protected final Vector3f center = new Vector3f();

    /**
     * the X-extent of the box (>=0, may be +Infinity)
     */
    float xExtent;
    /**
     * the Y-extent of the box (>=0, may be +Infinity)
     */
    float yExtent;
    /**
     * the Z-extent of the box (>=0, may be +Infinity)
     */
    float zExtent;

    /**
     * Instantiate a <code>BoundingBox</code> without initializing it.
     */
    public BoundingBox() {
    }

    /**
     * Instantiate a <code>BoundingBox</code> with given center and extents.
     *
     * @param c the coordinates of the center of the box (not null, not altered)
     * @param x the X-extent of the box (0 or greater, may be +Infinity)
     * @param y the Y-extent of the box (0 or greater, may be +Infinity)
     * @param z the Z-extent of the box (0 or greater, may be +Infinity)
     */
    public BoundingBox(Vector3f c, float x, float y, float z) {
        this.center.set(c);
        this.xExtent = x;
        this.yExtent = y;
        this.zExtent = z;
    }

    /**
     * Instantiate a <code>BoundingBox</code> equivalent to an existing box.
     *
     * @param source the existing box (not null, not altered)
     */
    public BoundingBox(BoundingBox source) {
        this.center.set(source.center);
        this.xExtent = source.xExtent;
        this.yExtent = source.yExtent;
        this.zExtent = source.zExtent;
    }

    /**
     * Instantiate a BoundingBox with the specified extremes.
     *
     * @param min the desired minimum coordinate value for each axis (not null,
     * not altered)
     * @param max the desired maximum coordinate value for each axis (not null,
     * not altered)
     */
    public BoundingBox(Vector3f min, Vector3f max) {
        setMinMax(min, max);
    }

    /**
     * <code>computeFromPoints</code> creates a new Bounding Box from a given
     * set of points. It uses the <code>containAABB</code> method as default.
     *
     * @param points
     *            the points to contain.
     */
    public void computeFromPoints(FloatBuffer points) {
        if (points.remaining() < 3) {
            return;
        }
        float minX = Float.POSITIVE_INFINITY,
                minY = Float.POSITIVE_INFINITY,
                minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY,
                maxY = Float.NEGATIVE_INFINITY,
                maxZ = Float.NEGATIVE_INFINITY;
        for (int i = points.position(); i < points.limit(); i += 3) {
            float x = points.get(i);
            float y = points.get(i + 1);
            float z = points.get(i + 2);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }
        center.set(minX + maxX, minY + maxY, minZ + maxZ).multLocal(0.5f);
        xExtent = maxX - center.x;
        yExtent = maxY - center.y;
        zExtent = maxZ - center.z;
    }

    @Override
    public void setFromPoints(FieldArray<? extends ValueField<Vector3f>> field) {
        float minX = Float.POSITIVE_INFINITY,
                minY = Float.POSITIVE_INFINITY,
                minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY,
                maxY = Float.NEGATIVE_INFINITY,
                maxZ = Float.NEGATIVE_INFINITY;
        Vector3f p = new Vector3f();
        for (ValueField<Vector3f> i : field) {
            i.get(p);
            minX = Math.min(minX, p.x);
            minY = Math.min(minY, p.y);
            minZ = Math.min(minZ, p.z);
            maxX = Math.max(maxX, p.x);
            maxY = Math.max(maxY, p.y);
            maxZ = Math.max(maxZ, p.z);
        }
        center.set(minX + maxX, minY + maxY, minZ + maxZ);
        center.multLocal(0.5f);
        xExtent = maxX - center.x;
        yExtent = maxY - center.y;
        zExtent = maxZ - center.z;
    }

    /**
     * <code>computeFromTris</code> creates a new Bounding Box from a given
     * set of triangles. It is used in OBBTree calculations.
     *
     * @param tris triangle data (unaffected)
     * @param start the index of the first triangle to be used
     * @param end the index of the triangle after the last one to be used
     */
    public void computeFromTris(Triangle[] tris, int start, int end) {
        if (end - start <= 0) {
            return;
        }

        TempVars vars = TempVars.get();

        Vector3f min = vars.vect1.set(new Vector3f(Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY));
        Vector3f max = vars.vect2.set(new Vector3f(Float.NEGATIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY));

        Vector3f point;
        for (int i = start; i < end; i++) {
            point = tris[i].get(0);
            checkMinMax(min, max, point);
            point = tris[i].get(1);
            checkMinMax(min, max, point);
            point = tris[i].get(2);
            checkMinMax(min, max, point);
        }

        center.set(min.addLocal(max));
        center.multLocal(0.5f);

        xExtent = max.x - center.x;
        yExtent = max.y - center.y;
        zExtent = max.z - center.z;

        vars.release();
    }

    /**
     * Computes the box from a range of triangles.
     *
     * @param indices triangle indices
     * @param mesh mesh holding the triangles
     * @param start first index into {@code indices}
     * @param end index after the last index into {@code indices}
     * @deprecated retained for compatibility
     */
    @Deprecated
    public void computeFromTris(int[] indices, Mesh mesh, int start, int end) {
        if (end - start <= 0) {
            return;
        }

        TempVars vars = TempVars.get();

        Vector3f vect1 = vars.vect1;
        Vector3f vect2 = vars.vect2;
        Triangle triangle = vars.triangle;

        Vector3f min = vect1.set(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY);
        Vector3f max = vect2.set(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY);
        Vector3f point;

        for (int i = start; i < end; i++) {
            // build error here
            //mesh.getTriangle(indices[i], triangle);
            point = triangle.get(0);
            checkMinMax(min, max, point);
            point = triangle.get(1);
            checkMinMax(min, max, point);
            point = triangle.get(2);
            checkMinMax(min, max, point);
        }

        center.set(min.addLocal(max));
        center.multLocal(0.5f);

        xExtent = max.x - center.x;
        yExtent = max.y - center.y;
        zExtent = max.z - center.z;

        vars.release();
    }

    /**
     * Expands a minimum and maximum to include a point.
     *
     * @param min minimum, modified
     * @param max maximum, modified
     * @param point point
     */
    public static void checkMinMax(Vector3f min, Vector3f max, Vector3f point) {
        if (point.x < min.x) {
            min.x = point.x;
        }
        if (point.x > max.x) {
            max.x = point.x;
        }
        if (point.y < min.y) {
            min.y = point.y;
        }
        if (point.y > max.y) {
            max.y = point.y;
        }
        if (point.z < min.z) {
            min.z = point.z;
        }
        if (point.z > max.z) {
            max.z = point.z;
        }
    }

    /**
     * <code>containAABB</code> creates a minimum-volume axis-aligned bounding
     * box of the points, then selects the smallest enclosing sphere of the box
     * with the sphere centered at the boxes center.
     *
     * @param field
     *            the list of points.
     */
    public void containAABB(FieldArray<? extends ValueField<Vector3f>> field) {
        if (field == null) {
            return;
        }

        TempVars vars = TempVars.get();

        float minX = Float.POSITIVE_INFINITY,
                minY = Float.POSITIVE_INFINITY,
                minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY,
                maxY = Float.NEGATIVE_INFINITY,
                maxZ = Float.NEGATIVE_INFINITY;

        for (ValueField<Vector3f> i : field) {
            Vector3f p = i.get(vars.vect1);
            minX = Math.min(minX, p.x);
            minY = Math.min(minY, p.y);
            minZ = Math.min(minZ, p.z);
            maxX = Math.max(maxX, p.x);
            maxY = Math.max(maxY, p.y);
            maxZ = Math.max(maxZ, p.z);
        }

        vars.release();

        center.set(minX + maxX, minY + maxY, minZ + maxZ);
        center.multLocal(0.5f);

        xExtent = maxX - center.x;
        yExtent = maxY - center.y;
        zExtent = maxZ - center.z;
    }

    /**
     * <code>transform</code> modifies the center of the box to reflect the
     * change made via a rotation, translation and scale.
     *
     * @param trans
     *            the transform to apply
     */
    @Override
    public void transform(Transform trans) {
        transform(trans, this);
    }

    /**
     * <code>transform</code> modifies the center of the box to reflect the
     * change made via a rotation, translation and scale.
     *
     * @param trans
     *            the transform to apply
     * @param store
     *            box to store result in, may be this box
     * @return either store or a new BoundingBox
     */
    public BoundingBox transform(Transform trans, BoundingVolume store) {

        BoundingBox box;
        if (!(store instanceof BoundingBox)) {
            box = new BoundingBox();
        } else {
            box = (BoundingBox) store;
        }

        center.mult(trans.getScale(), box.center);
        trans.getRotation().mult(box.center, box.center);
        box.center.addLocal(trans.getTranslation());

        TempVars vars = TempVars.get();

        Matrix3f transMatrix = vars.tempMat3;
        transMatrix.set(trans.getRotation());
        // Make the rotation matrix all positive to get the maximum x/y/z extent
        transMatrix.absoluteLocal();

        Vector3f scale = trans.getScale();
        vars.vect1.set(xExtent * FastMath.abs(scale.x),
                yExtent * FastMath.abs(scale.y),
                zExtent * FastMath.abs(scale.z));
        transMatrix.mult(vars.vect1, vars.vect2);
        // Assign the biggest rotations after scales.
        box.xExtent = FastMath.abs(vars.vect2.getX());
        box.yExtent = FastMath.abs(vars.vect2.getY());
        box.zExtent = FastMath.abs(vars.vect2.getZ());

        vars.release();

        return box;
    }

    /**
     * Transforms the box by a matrix.
     *
     * @param trans transform
     * @param store box to store the result in, or null for a new one
     * @return the transformed box
     */
    public BoundingBox transform(Matrix4f trans, BoundingVolume store) {
        BoundingBox box;
        if (!(store instanceof BoundingBox)) {
            box = new BoundingBox();
        } else {
            box = (BoundingBox) store;
        }
        TempVars vars = TempVars.get();

        float w = trans.multProj(center, box.center);
        box.center.divideLocal(w);

        Matrix3f transMatrix = vars.tempMat3;
        trans.toRotationMatrix(transMatrix);

        // Make the rotation matrix all positive to get the maximum x/y/z extent
        transMatrix.absoluteLocal();

        vars.vect1.set(xExtent, yExtent, zExtent);
        transMatrix.mult(vars.vect1, vars.vect1);

        // Assign the biggest rotations after scales.
        box.xExtent = FastMath.abs(vars.vect1.getX());
        box.yExtent = FastMath.abs(vars.vect1.getY());
        box.zExtent = FastMath.abs(vars.vect1.getZ());

        vars.release();

        return box;
    }

    /**
     * <code>side</code> takes a plane (typically provided by a view
     * frustum) to determine which side this bound is on.
     *
     * @param plane
     *            the plane to check against.
     */
    @Override
    public Plane.Side side(Plane plane) {
        float radius = FastMath.abs(xExtent * plane.getNormal().getX())
                + FastMath.abs(yExtent * plane.getNormal().getY())
                + FastMath.abs(zExtent * plane.getNormal().getZ());

        float distance = plane.pseudoDistance(center);

        //changed to < and > to prevent floating point precision problems
        if (distance < -radius) {
            return Plane.Side.Negative;
        } else if (distance > radius) {
            return Plane.Side.Positive;
        } else {
            return Plane.Side.None;
        }
    }

    /**
     * <code>merge</code> combines this bounding box locally with a second
     * bounding volume. The result contains both the original box and the second
     * volume.
     *
     * @param volume the bounding volume to combine with this box (or null) (not
     * altered)
     * @return this box (with its components modified) or null if the second
     * volume is of some type other than AABB or Sphere
     * @deprecated This method modifies the receiver in place, which is
     *     inconsistent with {@link BoundingSphere#merge}. Use
     *     {@link VolumeUtils#merge} instead.
     */
    @Deprecated
    public BoundingVolume merge(BoundingVolume volume) {
        return mergeLocal(volume);
    }

    /**
     * <code>mergeLocal</code> combines this bounding box locally with a second
     * bounding volume. The result contains both the original box and the second
     * volume.
     *
     * @param volume the bounding volume to combine with this box (or null) (not
     * altered)
     * @return this box (with its components modified) or null if the second
     * volume is of some type other than AABB or Sphere
     */
    public BoundingVolume mergeLocal(BoundingVolume volume) {
        if (volume == null) {
            return this;
        }

        if (volume instanceof BoundingBox) {
            BoundingBox vBox = (BoundingBox) volume;
            return mergeLocal(vBox.center, vBox.xExtent, vBox.yExtent,
                    vBox.zExtent);
        } else if (volume instanceof BoundingSphere) {
            BoundingSphere vSphere = (BoundingSphere) volume;
            return mergeLocal(vSphere.center, vSphere.radius,
                    vSphere.radius, vSphere.radius);
        }
//        } else if (volume instanceof OrientedBoundingBox) {
//            return mergeOBB((OrientedBoundingBox) volume);
//        }
        return null;
    }

    /*
     * Merges this AABB with the given OBB.
     *
     * @param volume
     *            the OBB to merge this AABB with.
     * @return This AABB extended to fit the given OBB.
     */
//    private BoundingBox mergeOBB(OrientedBoundingBox volume) {
//        if (!volume.correctCorners)
//            volume.computeCorners();
//
//        TempVars vars = TempVars.get();
//        Vector3f min = vars.compVect1.set(center.x - xExtent, center.y - yExtent,
//                center.z - zExtent);
//        Vector3f max = vars.compVect2.set(center.x + xExtent, center.y + yExtent,
//                center.z + zExtent);
//
//        for (int i = 1; i < volume.vectorStore.length; i++) {
//            Vector3f temp = volume.vectorStore[i];
//            if (temp.x < min.x)
//                min.x = temp.x;
//            else if (temp.x > max.x)
//                max.x = temp.x;
//
//            if (temp.y < min.y)
//                min.y = temp.y;
//            else if (temp.y > max.y)
//                max.y = temp.y;
//
//            if (temp.z < min.z)
//                min.z = temp.z;
//            else if (temp.z > max.z)
//                max.z = temp.z;
//        }
//
//        center.set(min.addLocal(max));
//        center.multLocal(0.5f);
//
//        xExtent = max.x - center.x;
//        yExtent = max.y - center.y;
//        zExtent = max.z - center.z;
//        return this;
//    }

    /**
     * <code>mergeLocal</code> combines this bounding box locally with a second
     * bounding box described by its center and extents.
     *
     * @param c the center of the second box (not null, not altered)
     * @param x the X-extent of the second box
     * @param y the Y-extent of the second box
     * @param z the Z-extent of the second box
     * @return the resulting merged box.
     */
    private BoundingBox mergeLocal(Vector3f c, float x, float y, float z) {
        if (xExtent == Float.POSITIVE_INFINITY
                || x == Float.POSITIVE_INFINITY) {
            center.x = 0;
            xExtent = Float.POSITIVE_INFINITY;
        } else {
            float low = center.x - xExtent;
            if (low > c.x - x) {
                low = c.x - x;
            }
            float high = center.x + xExtent;
            if (high < c.x + x) {
                high = c.x + x;
            }
            center.x = (low + high) / 2;
            xExtent = high - center.x;
        }

        if (yExtent == Float.POSITIVE_INFINITY
                || y == Float.POSITIVE_INFINITY) {
            center.y = 0;
            yExtent = Float.POSITIVE_INFINITY;
        } else {
            float low = center.y - yExtent;
            if (low > c.y - y) {
                low = c.y - y;
            }
            float high = center.y + yExtent;
            if (high < c.y + y) {
                high = c.y + y;
            }
            center.y = (low + high) / 2;
            yExtent = high - center.y;
        }

        if (zExtent == Float.POSITIVE_INFINITY
                || z == Float.POSITIVE_INFINITY) {
            center.z = 0;
            zExtent = Float.POSITIVE_INFINITY;
        } else {
            float low = center.z - zExtent;
            if (low > c.z - z) {
                low = c.z - z;
            }
            float high = center.z + zExtent;
            if (high < c.z + z) {
                high = c.z + z;
            }
            center.z = (low + high) / 2;
            zExtent = high - center.z;
        }

        return this;
    }

    /**
     * <code>clone</code> creates a new BoundingBox object containing the same
     * data as this one.
     *
     * @param store
     *            where to store the cloned information. if null or wrong class,
     *            a new store is created.
     * @return the new BoundingBox
     */
    public BoundingBox clone(BoundingVolume store) {
        if (store instanceof BoundingBox) {
            BoundingBox rVal = (BoundingBox) store;
            rVal.center.set(center);
            rVal.xExtent = xExtent;
            rVal.yExtent = yExtent;
            rVal.zExtent = zExtent;
            return rVal;
        }

        BoundingBox rVal = new BoundingBox(center.clone(),
                xExtent, yExtent, zExtent);
        return rVal;
    }

    /**
     * Creates a new BoundingBox containing the same data as this one.
     *
     * @return the new BoundingBox
     */
    @Override
    public BoundingBox clone() {
        return clone(null);
    }

    /**
     * Tests for exact equality with the argument, distinguishing -0 from 0. If
     * {@code other} is null, false is returned. Either way, the current
     * instance is unaffected.
     *
     * @param other the object to compare (may be null, unaffected)
     * @return true if {@code this} and {@code other} have identical values,
     *     otherwise false
     */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof BoundingBox)) {
            return false;
        }

        if (this == other) {
            return true;
        }

        BoundingBox otherBoundingBox = (BoundingBox) other;
        if (Float.compare(xExtent, otherBoundingBox.xExtent) != 0) {
            return false;
        } else if (Float.compare(yExtent, otherBoundingBox.yExtent) != 0) {
            return false;
        } else if (Float.compare(zExtent, otherBoundingBox.zExtent) != 0) {
            return false;
        } else {
            return center.equals(otherBoundingBox.center);
        }
    }

    /**
     * Returns a hash code. If two bounding boxes have identical values, they
     * will have the same hash code. The current instance is unaffected.
     *
     * @return a 32-bit value for use in hashing
     */
    @Override
    public int hashCode() {
        int hash = Objects.hash(xExtent, yExtent, zExtent);
        hash = 59 * hash + center.hashCode();

        return hash;
    }

    /**
     * Tests for approximate equality with the specified bounding box, using the
     * specified tolerance. If {@code other} is null, false is returned. Either
     * way, the current instance is unaffected.
     *
     * @param aabb the bounding box to compare (unaffected) or null for none
     * @param epsilon the tolerance for each component
     * @return true if all components are within tolerance, otherwise false
     */
    public boolean isSimilar(BoundingBox aabb, float epsilon) {
        if (aabb == null) {
            return false;
        } else if (Float.compare(Math.abs(aabb.xExtent - xExtent), epsilon) > 0) {
            return false;
        } else if (Float.compare(Math.abs(aabb.yExtent - yExtent), epsilon) > 0) {
            return false;
        } else if (Float.compare(Math.abs(aabb.zExtent - zExtent), epsilon) > 0) {
            return false;
        } else if (!center.isSimilar(aabb.getCenter(), epsilon)) {
            return false;
        }
        return true;
    }

    /**
     * <code>toString</code> returns the string representation of this object.
     * The form is: "[Center: vector xExtent: X.XX yExtent: Y.YY zExtent:
     * Z.ZZ]".
     *
     * @return the string representation of this.
     */
    @Override
    public String toString() {
        return getClass().getSimpleName() + " [Center: " + center + "  xExtent: "
                + xExtent + "  yExtent: " + yExtent + "  zExtent: " + zExtent
                + "]";
    }

    /**
     * intersects determines if this Bounding Box intersects with another given
     * bounding volume. If so, true is returned, otherwise, false is returned.
     * Boxes and spheres are tested here; other volumes are left to
     * {@link BoundingVolume#intersects(BoundingVolume) BoundingVolume}.
     *
     * @see BoundingVolume#intersects(com.jme3.bounding.BoundingVolume)
     */
    @Override
    public boolean intersects(BoundingVolume bv) {
        if (bv instanceof BoundingBox) {
            return intersectsBoundingBox((BoundingBox) bv);
        } else if (bv instanceof BoundingSphere) {
            return intersectsSphere((BoundingSphere) bv);
        }
        return BoundingVolume.super.intersects(bv);
    }

    /**
     * determines if this bounding box intersects a given bounding sphere.
     *
     * @param bs the sphere to test (not null, unaffected)
     * @return true if they intersect, otherwise false
     */
    public boolean intersectsSphere(BoundingSphere bs) {
        return bs.intersectsBoundingBox(this);
    }

    /**
     * determines if this bounding box intersects a given bounding box. If the
     * two boxes intersect in any way, true is returned. Otherwise, false is
     * returned.
     *
     * @param bb other box
     * @return true if they intersect
     */
    public boolean intersectsBoundingBox(BoundingBox bb) {
        assert Vector3f.isValidVector(center) && Vector3f.isValidVector(bb.center);

        if (center.x + xExtent < bb.center.x - bb.xExtent
                || center.x - xExtent > bb.center.x + bb.xExtent) {
            return false;
        } else if (center.y + yExtent < bb.center.y - bb.yExtent
                || center.y - yExtent > bb.center.y + bb.yExtent) {
            return false;
        } else if (center.z + zExtent < bb.center.z - bb.zExtent
                || center.z - zExtent > bb.center.z + bb.zExtent) {
            return false;
        } else {
            return true;
        }
    }

    /*
     * determines if this bounding box intersects with a given oriented bounding
     * box.
     *
     * @see com.jme.bounding.BoundingVolume#intersectsOrientedBoundingBox(com.jme.bounding.OrientedBoundingBox)
     */
//    public boolean intersectsOrientedBoundingBox(OrientedBoundingBox obb) {
//        return obb.intersectsBoundingBox(this);
//    }
    /**
     * determines if this bounding box intersects with a given ray object. If an
     * intersection has occurred, true is returned, otherwise false is returned.
     *
     * @param ray ray
     * @return true if they intersect
     */
    public boolean intersects(Ray ray) {
        assert Vector3f.isValidVector(center);

        float rhs;

        TempVars vars = TempVars.get();

        Vector3f diff = ray.origin.subtract(getCenter(vars.vect2), vars.vect1);

        final float[] fWdU = vars.fWdU;
        final float[] fAWdU = vars.fAWdU;
        final float[] fDdU = vars.fDdU;
        final float[] fADdU = vars.fADdU;
        final float[] fAWxDdU = vars.fAWxDdU;

        fWdU[0] = ray.getDirection().dot(Vector3f.UNIT_X);
        fAWdU[0] = FastMath.abs(fWdU[0]);
        fDdU[0] = diff.dot(Vector3f.UNIT_X);
        fADdU[0] = FastMath.abs(fDdU[0]);
        if (fADdU[0] > xExtent && fDdU[0] * fWdU[0] >= 0.0) {
            vars.release();
            return false;
        }

        fWdU[1] = ray.getDirection().dot(Vector3f.UNIT_Y);
        fAWdU[1] = FastMath.abs(fWdU[1]);
        fDdU[1] = diff.dot(Vector3f.UNIT_Y);
        fADdU[1] = FastMath.abs(fDdU[1]);
        if (fADdU[1] > yExtent && fDdU[1] * fWdU[1] >= 0.0) {
            vars.release();
            return false;
        }

        fWdU[2] = ray.getDirection().dot(Vector3f.UNIT_Z);
        fAWdU[2] = FastMath.abs(fWdU[2]);
        fDdU[2] = diff.dot(Vector3f.UNIT_Z);
        fADdU[2] = FastMath.abs(fDdU[2]);
        if (fADdU[2] > zExtent && fDdU[2] * fWdU[2] >= 0.0) {
            vars.release();
            return false;
        }

        Vector3f wCrossD = ray.getDirection().cross(diff, vars.vect2);

        fAWxDdU[0] = FastMath.abs(wCrossD.dot(Vector3f.UNIT_X));
        rhs = yExtent * fAWdU[2] + zExtent * fAWdU[1];
        if (fAWxDdU[0] > rhs) {
            vars.release();
            return false;
        }

        fAWxDdU[1] = FastMath.abs(wCrossD.dot(Vector3f.UNIT_Y));
        rhs = xExtent * fAWdU[2] + zExtent * fAWdU[0];
        if (fAWxDdU[1] > rhs) {
            vars.release();
            return false;
        }

        fAWxDdU[2] = FastMath.abs(wCrossD.dot(Vector3f.UNIT_Z));
        rhs = xExtent * fAWdU[1] + yExtent * fAWdU[0];
        if (fAWxDdU[2] > rhs) {
            vars.release();
            return false;
        }

        vars.release();
        return true;
    }

    /**
     * @see com.jme3.bounding.BoundingVolume#intersects(com.jme3.math.Ray)
     */
    private int collideWithRay(Ray ray, CollisionResults results) {
        TempVars vars = TempVars.get();
        try {
            Vector3f diff = vars.vect1.set(ray.origin).subtractLocal(center);
            Vector3f direction = vars.vect2.set(ray.direction);

            //float[] t = {0f, Float.POSITIVE_INFINITY};
            float[] t = vars.fWdU; // use one of the tempvars arrays
            t[0] = 0;
            t[1] = Float.POSITIVE_INFINITY;

            float saveT0 = t[0], saveT1 = t[1];
            boolean notEntirelyClipped = clip(+direction.x, -diff.x - xExtent, t)
                    && clip(-direction.x, +diff.x - xExtent, t)
                    && clip(+direction.y, -diff.y - yExtent, t)
                    && clip(-direction.y, +diff.y - yExtent, t)
                    && clip(+direction.z, -diff.z - zExtent, t)
                    && clip(-direction.z, +diff.z - zExtent, t);

            if (notEntirelyClipped && (t[0] != saveT0 || t[1] != saveT1)) {
                if (t[1] > t[0]) {
                    float[] distances = t;
                    Vector3f point0 = new Vector3f(ray.direction).multLocal(distances[0]).addLocal(ray.origin);
                    Vector3f point1 = new Vector3f(ray.direction).multLocal(distances[1]).addLocal(ray.origin);

                    CollisionResult result = new CollisionResult(point0, distances[0]);
                    results.addCollision(result);
                    result = new CollisionResult(point1, distances[1]);
                    results.addCollision(result);
                    return 2;
                }

                Vector3f point = new Vector3f(ray.direction).multLocal(t[0]).addLocal(ray.origin);
                CollisionResult result = new CollisionResult(point, t[0]);
                results.addCollision(result);
                return 1;
            }
            return 0;
        } finally {
            vars.release();
        }
    }

    private int collideWithRay(Ray ray) {
        TempVars vars = TempVars.get();
        try {
            Vector3f diff = vars.vect1.set(ray.origin).subtractLocal(center);
            Vector3f direction = vars.vect2.set(ray.direction);

            //float[] t = {0f, Float.POSITIVE_INFINITY};
            float[] t = vars.fWdU; // use one of the tempvars arrays
            t[0] = 0;
            t[1] = Float.POSITIVE_INFINITY;

            float saveT0 = t[0], saveT1 = t[1];
            boolean notEntirelyClipped = clip(+direction.x, -diff.x - xExtent, t)
                    && clip(-direction.x, +diff.x - xExtent, t)
                    && clip(+direction.y, -diff.y - yExtent, t)
                    && clip(-direction.y, +diff.y - yExtent, t)
                    && clip(+direction.z, -diff.z - zExtent, t)
                    && clip(-direction.z, +diff.z - zExtent, t);

            if (notEntirelyClipped && (t[0] != saveT0 || t[1] != saveT1)) {
                if (t[1] > t[0]) {
                    return 2;
                } else {
                    return 1;
                }
            }
            return 0;
        } finally {
            vars.release();
        }
    }

    @Override
    public int collideWith(Collidable other, CollisionResults results) {
        if (other instanceof Ray) {
            Ray ray = (Ray) other;
            return collideWithRay(ray, results);
        } else if (other instanceof Triangle) {
            Triangle t = (Triangle) other;
            if (intersects(t.get1(), t.get2(), t.get3())) {
                CollisionResult r = new CollisionResult();
                results.addCollision(r);
                return 1;
            }
            return 0;
        } else if (other instanceof BoundingVolume) {
            if (intersects((BoundingVolume) other)) {
                CollisionResult r = new CollisionResult();
                results.addCollision(r);
                return 1;
            }
            return 0;
        } else if (other instanceof Scene || other instanceof Node) {
            return other.collideWith(this, results);
        } else {
            throw new UnsupportedCollisionException("With: " + other.getClass().getSimpleName());
        }
    }

    /**
     * Collides this box with a ray, triangle or bounding volume.
     *
     * @param other object to collide with
     * @return number of collisions
     * @throws com.jme3.collision.UnsupportedCollisionException for other types
     */
    public int collideWith(Collidable other) {
        if (other instanceof Ray) {
            Ray ray = (Ray) other;
            return collideWithRay(ray);
        } else if (other instanceof Triangle) {
            Triangle t = (Triangle) other;
            if (intersects(t.get1(), t.get2(), t.get3())) {
                return 1;
            }
            return 0;
        } else if (other instanceof BoundingVolume) {
            return intersects((BoundingVolume) other) ? 1 : 0;
        } else {
            throw new UnsupportedCollisionException("With: " + other.getClass().getSimpleName());
        }
    }

    /**
     * C code ported from <a href="http://www.cs.lth.se/home/Tomas_Akenine_Moller/code/tribox3.txt">
     * http://www.cs.lth.se/home/Tomas_Akenine_Moller/code/tribox3.txt</a>
     *
     * @param v1 The first point in the triangle
     * @param v2 The second point in the triangle
     * @param v3 The third point in the triangle
     * @return True if the bounding box intersects the triangle, false
     * otherwise.
     */
    public boolean intersects(Vector3f v1, Vector3f v2, Vector3f v3) {
        return Intersection.intersect(this, v1, v2, v3);
    }

    /**
     * Tests whether a point is strictly inside the box.
     *
     * @param point point
     * @return true if inside
     */
    public boolean contains(Vector3f point) {
        return FastMath.abs(center.x - point.x) < xExtent
                && FastMath.abs(center.y - point.y) < yExtent
                && FastMath.abs(center.z - point.z) < zExtent;
    }

    /**
     * Tests whether a point is inside or on the box.
     *
     * @param point point
     * @return true if inside or on the surface
     */
    public boolean intersects(Vector3f point) {
        return FastMath.abs(center.x - point.x) <= xExtent
                && FastMath.abs(center.y - point.y) <= yExtent
                && FastMath.abs(center.z - point.z) <= zExtent;
    }

    @Override
    public float distanceSqToEdge(Vector3f point) {
        float sqrDistance = 0.0f;
        float delta;
        float closestX = point.x - center.x;

        if (closestX < -xExtent) {
            delta = closestX + xExtent;
            sqrDistance += delta * delta;
        } else if (closestX > xExtent) {
            delta = closestX - xExtent;
            sqrDistance += delta * delta;
        }

        float closestY = point.y - center.y;
        if (closestY < -yExtent) {
            delta = closestY + yExtent;
            sqrDistance += delta * delta;
        } else if (closestY > yExtent) {
            delta = closestY - yExtent;
            sqrDistance += delta * delta;
        }

        float closestZ = point.z - center.z;
        if (closestZ < -zExtent) {
            delta = closestZ + zExtent;
            sqrDistance += delta * delta;
        } else if (closestZ > zExtent) {
            delta = closestZ - zExtent;
            sqrDistance += delta * delta;
        }

        return sqrDistance;
    }

    /**
     * <code>clip</code> determines if a line segment intersects the current
     * test plane.
     *
     * @param denom
     *            the denominator of the line segment.
     * @param numerator
     *            the numerator of the line segment.
     * @param t
     *            test values of the plane.
     * @return true if the line segment intersects the plane, false otherwise.
     */
    private boolean clip(float denom, float numerator, float[] t) {
        // Return value is 'true' if line segment intersects the current test
        // plane. Otherwise, 'false' is returned, in which case the line segment
        // is entirely clipped.
        if (denom > 0.0f) {
            // This is the old if statement...
            // if (numerator > denom * t[1]) {
            //
            // The problem is that what is actually stored is
            // numerator/denom.  In non-floating point, this math should
            // work out the same but in floating point there can
            // be subtle math errors.  The multiply will exaggerate
            // errors that may have been introduced when the value
            // was originally divided.
            //
            // This is especially true when the bounding box has zero
            // extents in some plane because the error rate is critical.
            // comparing a to b * c is not the same as comparing a/b to c
            // in this case.  In fact, I tried converting this method to
            // double and the and the error was in the last decimal place.
            //
            // So, instead, we now compare the divided version to the divided
            // version.  We lose some slight performance here as divide
            // will be more expensive than the divide.  Some microbenchmarks
            // show divide to be 3x slower than multiple on Java 1.6.
            // BUT... we also saved a multiply in the non-clipped case because
            // we can reuse the divided version in both if checks.
            // I think it's better to be right in this case.
            //
            // Bug that I'm fixing: rays going right through quads at certain
            // angles and distances because they fail the bounding box test.
            // Many Bothans died bring you this fix.
            //    -pspeed
            float newT = numerator / denom;
            if (newT > t[1]) {
                return false;
            }
            if (newT > t[0]) {
                t[0] = newT;
            }
            return true;
        } else if (denom < 0.0f) {
            // Old if statement... see above
            // if (numerator > denom * t[0]) {
            //
            // Note though that denom is always negative in this block.
            // When we move it over to the other side we have to flip
            // the comparison.  Algebra for the win.
            float newT = numerator / denom;
            if (newT < t[0]) {
                return false;
            }
            if (newT < t[1]) {
                t[1] = newT;
            }
            return true;
        } else {
            return numerator <= 0.0;
        }
    }

    /**
     * Query extent.
     *
     * @param store
     *            where extent gets stored - null to return a new vector
     * @return store / new vector
     */
    public Vector3f getExtent(Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }
        store.set(xExtent, yExtent, zExtent);
        return store;
    }

    /**
     * Determine the X-axis distance between the center and the boundary.
     *
     * @return the distance
     */
    public float getXExtent() {
        return xExtent;
    }

    /**
     * Determine the Y-axis distance between the center and the boundary.
     *
     * @return the distance
     */
    public float getYExtent() {
        return yExtent;
    }

    /**
     * Determine the Z-axis distance between the center and the boundary.
     *
     * @return the distance
     */
    public float getZExtent() {
        return zExtent;
    }

    /**
     * Alter the X-axis distance between the center and the boundary.
     *
     * @param xExtent the desired distance (&ge;0)
     */
    public void setXExtent(float xExtent) {
        if (xExtent < 0) {
            throw new IllegalArgumentException();
        }

        this.xExtent = xExtent;
    }

    /**
     * Alter the Y-axis distance between the center and the boundary.
     *
     * @param yExtent the desired distance (&ge;0)
     */
    public void setYExtent(float yExtent) {
        if (yExtent < 0) {
            throw new IllegalArgumentException();
        }

        this.yExtent = yExtent;
    }

    /**
     * Alter the Z-axis distance between the center and the boundary.
     *
     * @param zExtent the desired distance (&ge;0)
     */
    public void setZExtent(float zExtent) {
        if (zExtent < 0) {
            throw new IllegalArgumentException();
        }

        this.zExtent = zExtent;
    }

    /**
     * Determine the minimum coordinate value for each axis.
     *
     * @param store storage for the result (modified if not null)
     * @return either storeResult or a new vector
     */
    public Vector3f getMin(Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }
        store.set(center).subtractLocal(xExtent, yExtent, zExtent);
        return store;
    }

    /**
     * Determine the maximum coordinate value for each axis.
     *
     * @param store storage for the result (modified if not null)
     * @return either storeResult or a new vector
     */
    public Vector3f getMax(Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }
        store.set(center).addLocal(xExtent, yExtent, zExtent);
        return store;
    }

    /**
     * Reconfigure with the specified extremes.
     *
     * @param min the desired minimum coordinate value for each axis (not null,
     * not altered)
     * @param max the desired maximum coordinate value for each axis (not null,
     * not altered)
     */
    public void setMinMax(Vector3f min, Vector3f max) {
        this.center.set(max).addLocal(min).multLocal(0.5f);
        xExtent = FastMath.abs(max.x - center.x);
        yExtent = FastMath.abs(max.y - center.y);
        zExtent = FastMath.abs(max.z - center.z);
    }

    /**
     * Returns the volume.
     *
     * @return volume
     */
    public float getVolume() {
        return (8 * xExtent * yExtent * zExtent);
    }

    /**
     * Gets the center of the box. The returned vector is the box's own, so changes to it
     * move the box.
     *
     * @return the center (not null)
     */
    public Vector3f getCenter() {
        return center;
    }

    /**
     * Copies the center of the box to {@code store}.
     *
     * @param store storage for the result (modified if not null)
     * @return the center (either store or a new vector)
     */
    public Vector3f getCenter(Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }
        return store.set(center);
    }

    /**
     * Moves the box so it is centered at {@code newCenter}.
     *
     * @param newCenter the new center (not null, unaffected)
     */
    public void setCenter(Vector3f newCenter) {
        center.set(newCenter);
    }

    /**
     * Moves the box so it is centered at the given coordinates.
     *
     * @param x the X coordinate of the new center
     * @param y the Y coordinate of the new center
     * @param z the Z coordinate of the new center
     */
    public void setCenter(float x, float y, float z) {
        center.set(x, y, z);
    }

    /**
     * Returns a box to store a result in.
     *
     * @param store box, or null
     * @return {@code store}, or a new box if null
     */
    public static BoundingBox storage(BoundingBox store) {
        return store != null ? store : new BoundingBox();
    }

    /**
     * Transforms bounding box {@code i2} by transform {@code i1} to produce bounding box {@code i3}
     *
     * @param d1 input transform data array
     * @param i1 input transform index
     * @param d2 input bounding box data array
     * @param i2 input bounding box index
     * @param d3 output bounding box data array
     * @param i3 output bounding box index
     */
    public static void transform(float[] d1, int i1, float[] d2, int i2, float[] d3, int i3) {
        if (Float.isNaN(d2[i2 + CENTER_X])) { // box is imaginary
            copy(d2, i2, d3, i3);
            return;
        }
        Vector3f.mult(d1, i1 + Transform.SCALE_X, d2, i2 + CENTER_X, d3, i3 + CENTER_X);
        Quaternion.multVector3(d1, i1 + Transform.ROTATION_X, d3, i3 + CENTER_X, d3, i3 + CENTER_X);
        Vector3f.add(d1, i1 + Transform.TRANSLATION_X, d3, i3 + CENTER_X, d3, i3 + CENTER_X);
        TempVars vars = TempVars.get();
        Matrix3f mat = Quaternion.toMatrix(d1, i1 + Transform.ROTATION_X, vars.tempMat3);
        // Make the rotation matrix all positive to get the maximum x/y/z extent
        mat.absoluteLocal();
        vars.vect1.set(d2[i2 + EXTENT_X] * FastMath.abs(d1[i1 + Transform.SCALE_X]),
                d2[i2 + EXTENT_Y] * FastMath.abs(d1[i1 + Transform.SCALE_Y]),
                d2[i2 + EXTENT_Z] * FastMath.abs(d1[i1 + Transform.SCALE_Z]));
        mat.mult(vars.vect1, vars.vect2);
        // Assign the biggest rotations after scales.
        Vector3f.inject(d3, i3 + EXTENT_X, vars.vect2.absLocal());
        vars.release();
    }

    /**
     * Extracts bounding box {@code i} to a {@link BoundingVolume}. If bounding box {@code i}
     * is not null, a {@link BoundingBox} is returned. Otherwise, a {@link NullVolume} is returned.
     *
     * @param d bounding box data array
     * @param i bounding box index
     * @param store BoundingBox instance to store the result if bounding box {@code i} is not null
     * @return bounding volume
     */
    public static BoundingVolume extractVolume(float[] d, int i, @Nullable BoundingBox store) {
        if (Float.isNaN(d[i + CENTER_X])) {
            return NullVolume.INSTANCE;
        }
        store = storage(store);
        store.center.x = d[i + CENTER_X];
        store.center.y = d[i + CENTER_Y];
        store.center.z = d[i + CENTER_Z];
        store.xExtent = d[i + EXTENT_X];
        store.yExtent = d[i + EXTENT_Y];
        store.zExtent = d[i + EXTENT_Z];
        return store;
    }

    /**
     * Reads packed box data, without checking for null boxes.
     *
     * @param d box data array
     * @param i box index
     * @param store box to store the result in, or null for a new one
     * @return the box
     */
    public static BoundingBox extractLiteral(float[] d, int i, @Nullable BoundingBox store) {
        store = storage(store);
        store.center.x = d[i + CENTER_X];
        store.center.y = d[i + CENTER_Y];
        store.center.z = d[i + CENTER_Z];
        store.xExtent = d[i + EXTENT_X];
        store.yExtent = d[i + EXTENT_Y];
        store.zExtent = d[i + EXTENT_Z];
        return store;
    }

    /**
     * Sets bounding box {@code i} from {@code box}.
     *
     * @param d bounding box data array
     * @param i bounding box index
     * @param box box to assign from
     */
    public static void inject(float[] d, int i, BoundingBox box) {
        d[i + CENTER_X] = box.center.x;
        d[i + CENTER_Y] = box.center.y;
        d[i + CENTER_Z] = box.center.z;
        d[i + EXTENT_X] = box.xExtent;
        d[i + EXTENT_Y] = box.yExtent;
        d[i + EXTENT_Z] = box.zExtent;
    }

    /**
     * Writes a sphere's bounding box into packed box data.
     *
     * @param d box data array
     * @param i box index
     * @param sphere sphere
     */
    public static void inject(float[] d, int i, BoundingSphere sphere) {
        d[i + CENTER_X] = sphere.center.x;
        d[i + CENTER_Y] = sphere.center.y;
        d[i + CENTER_Z] = sphere.center.z;
        d[i + EXTENT_X] = sphere.radius;
        d[i + EXTENT_Y] = sphere.radius;
        d[i + EXTENT_Z] = sphere.radius;
    }

    /**
     * Writes a volume into packed box data.
     *
     * @param d box data array
     * @param i box index
     * @param volume box, sphere or null volume
     * @throws UnsupportedOperationException for other volume types
     */
    public static void inject(float[] d, int i, BoundingVolume volume) {
        if (volume instanceof BoundingBox) {
            inject(d, i, (BoundingBox)volume);
        } else if (volume instanceof BoundingSphere) {
            inject(d, i, (BoundingSphere)volume);
        } else if (volume instanceof NullVolume) {
            makeNull(d, i);
        } else {
            throw new UnsupportedOperationException(volume.getClass() + " is not implemented.");
        }
    }

    /**
     * Merges bounding box {@code i1} and bounding box {@code i2} and produces bounding box {@code i3}.
     *
     * @param d1 first input bounding box data array
     * @param i1 first input bounding box index
     * @param d2 second input bounding box data array
     * @param i2 second input bounding box index
     * @param d3 output bounding box data array
     * @param i3 output bounding box index
     */
    public static void merge(float[] d1, int i1, float[] d2, int i2, float[] d3, int i3) {
        if (Float.isNaN(d1[i1 + CENTER_X])) {
            copy(d2, i2, d3, i3);
        } else if (Float.isNaN(d2[i2 + CENTER_X])) {
            copy(d1, i1, d3, i3);
        } else {
            float minX = Math.min(d1[i1 + CENTER_X] - d1[i1 + EXTENT_X], d2[i2 + CENTER_X] - d2[i2 + EXTENT_X]);
            float minY = Math.min(d1[i1 + CENTER_Y] - d1[i1 + EXTENT_Y], d2[i2 + CENTER_Y] - d2[i2 + EXTENT_Y]);
            float minZ = Math.min(d1[i1 + CENTER_Z] - d1[i1 + EXTENT_Z], d2[i2 + CENTER_Z] - d2[i2 + EXTENT_Z]);
            float maxX = Math.max(d1[i1 + CENTER_X] + d1[i1 + EXTENT_X], d2[i2 + CENTER_X] + d2[i2 + EXTENT_X]);
            float maxY = Math.max(d1[i1 + CENTER_Y] + d1[i1 + EXTENT_Y], d2[i2 + CENTER_Y] + d2[i2 + EXTENT_Y]);
            float maxZ = Math.max(d1[i1 + CENTER_Z] + d1[i1 + EXTENT_Z], d2[i2 + CENTER_Z] + d2[i2 + EXTENT_Z]);
            d3[i3 + CENTER_X] = minX + (d3[i3 + EXTENT_X] = (maxX - minX) * 0.5f);
            d3[i3 + CENTER_Y] = minY + (d3[i3 + EXTENT_Y] = (maxY - minY) * 0.5f);
            d3[i3 + CENTER_Z] = minZ + (d3[i3 + EXTENT_Z] = (maxZ - minZ) * 0.5f);
        }
    }

    /**
     * Copies bounding box {@code i1} to bounding box {@code i2}.
     *
     * @param d1 input bounding box data array
     * @param i1 input bounding box index
     * @param d2 output bounding box data array
     * @param i2 output bounding box index
     */
    public static void copy(float[] d1, int i1, float[] d2, int i2) {
        System.arraycopy(d1, i1, d2, i2, 6);
    }

    /**
     * Tests whether packed box data intersects a sphere.
     *
     * @param d box data array
     * @param i box index
     * @param sphere sphere
     * @return true if they intersect
     */
    public static boolean intersects(float[] d, int i, BoundingSphere sphere) {
        // Arvo's algorithm
        float distSqr = sphere.radius * sphere.radius;

        float minX = d[i + CENTER_X] - d[i + EXTENT_X];
        float maxX = d[i + CENTER_X] + d[i + EXTENT_X];
        float minY = d[i + CENTER_Y] - d[i + EXTENT_Y];
        float maxY = d[i + CENTER_Y] + d[i + EXTENT_Y];
        float minZ = d[i + CENTER_Z] - d[i + EXTENT_Z];
        float maxZ = d[i + CENTER_Z] + d[i + EXTENT_Z];

        if (d[i + CENTER_X] < minX)
            distSqr -= FastMath.sqr(d[i + CENTER_X] - minX);
        else if (d[i + CENTER_X] > maxX)
            distSqr -= FastMath.sqr(d[i + CENTER_X] - maxX);

        if (d[i + CENTER_Y] < minY)
            distSqr -= FastMath.sqr(d[i + CENTER_Y] - minY);
        else if (d[i + CENTER_Y] > maxY)
            distSqr -= FastMath.sqr(d[i + CENTER_Y] - maxY);

        if (d[i + CENTER_Z] < minZ)
            distSqr -= FastMath.sqr(d[i + CENTER_Z] - minZ);
        else if (d[i + CENTER_Z] > maxZ)
            distSqr -= FastMath.sqr(d[i + CENTER_Z] - maxZ);

        return distSqr > 0;
    }

    /**
     * Returns which side of a plane packed box data is on.
     *
     * @param d box data array
     * @param i box index
     * @param plane plane
     * @return side
     */
    public static Plane.Side side(float[] d, int i, Plane plane) {
        float radius = FastMath.abs(d[i + EXTENT_X] * plane.getNormal().getX())
                + FastMath.abs(d[i + EXTENT_Y] * plane.getNormal().getY())
                + FastMath.abs(d[i + EXTENT_Z] * plane.getNormal().getZ());

        //float distance = plane.pseudoDistance(center); // equivalent to:
        float distance = plane.getNormal().x * d[i + CENTER_X]
                + plane.getNormal().y * d[i + CENTER_Y]
                + plane.getNormal().z * d[i + CENTER_Z] - plane.getConstant();

        //changed to < and > to prevent floating point precision problems
        if (distance < -radius) {
            return Plane.Side.Negative;
        } else if (distance > radius) {
            return Plane.Side.Positive;
        } else {
            return Plane.Side.None;
        }
    }

    /**
     * Makes bounding box {@code i} null. Null bounding boxes are unable to affect other volumes when merged.
     *
     * @param d bounding box data aray
     * @param i bounding box index
     */
    public static void makeNull(float[] d, int i) {
        d[i + CENTER_X] = Float.NaN;
    }

}
