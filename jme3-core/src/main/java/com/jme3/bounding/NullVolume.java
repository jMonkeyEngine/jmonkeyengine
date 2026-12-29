package com.jme3.bounding;

import com.jme3.math.*;
import com.jme3.util.struct.FieldArray;
import com.jme3.util.struct.ValueField;

/**
 * Volume that cannot be collided with. Geometries with this volume can never be visible.
 */
public class NullVolume implements BoundingVolume {

    /** Shared instance. */
    public static final NullVolume INSTANCE = new NullVolume();

    @Override
    public void setFromPoints(FieldArray<? extends ValueField<Vector3f>> points) {}

    @Override
    public void transform(Transform transform) {}

    @Override
    public Plane.Side side(Plane plane) {
        return Plane.Side.None;
    }

    @Override
    public float distanceSqToEdge(Vector3f point) {
        return Float.POSITIVE_INFINITY;
    }

    @Override
    public float distanceToEdge(Vector3f point) {
        return Float.POSITIVE_INFINITY;
    }

    @Override
    public boolean intersects(BoundingVolume volume) {
        return false;
    }

}
