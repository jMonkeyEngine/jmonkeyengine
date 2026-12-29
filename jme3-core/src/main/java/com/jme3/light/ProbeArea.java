package com.jme3.light;

import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingSphere;
import com.jme3.export.Savable;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector3f;
import com.jme3.camera.Camera;
import com.jme3.util.TempVars;

/**
 * Region a light probe affects.
 */
public interface ProbeArea extends Savable, Cloneable{

    /**
     * Sets the center.
     *
     * @param center center
     */
    public void setCenter(Vector3f center);

    /**
     * Returns the radius.
     *
     * @return radius
     */
    public float getRadius();

    /**
     * Sets the radius.
     *
     * @param radius radius
     */
    public void setRadius(float radius);

    /**
     * Returns the matrix describing the area to shaders.
     *
     * @return matrix
     */
    public Matrix4f getUniformMatrix();

    /**
     * Tests whether the area intersects a box.
     *
     * @param box the BoundingBox to test for intersection
     * @param vars storage for temporary data
     * @return true if the area and the box intersect, otherwise false
     */
    public boolean intersectsBox(BoundingBox box, TempVars vars);

    /**
     * Tests whether the area intersects a sphere.
     *
     * @param sphere the BoundingSphere to test for intersection
     * @param vars storage for temporary data
     * @return true if the area and the sphere intersect, otherwise false
     */
    public boolean intersectsSphere(BoundingSphere sphere, TempVars vars);

    /**
     * Tests whether the area intersects a camera's frustum.
     *
     * @param camera the Camera whose frustum will be tested for intersection
     * @param vars storage for temporary data
     * @return true if the area and the frustum intersect, otherwise false
     */
    public abstract boolean intersectsFrustum(Camera camera, TempVars vars);
}
