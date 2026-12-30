package com.jme3.camera;

import com.jme3.bounding.BoundingVolume;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;

/**
 * {@link Camera} that adds behavior, such as a projection, on top of a base camera it forwards
 * every method to by default.
 */
public abstract class ExtensionCamera implements Camera {

    /** Camera this extension forwards to. */
    protected Camera base;

    /**
     * Creates an extension camera.
     */
    public ExtensionCamera() {
        this(new BaseCamera());
    }

    /**
     * Creates an extension of a camera.
     *
     * @param base camera to extend
     */
    public ExtensionCamera(Camera base) {
        this.base = base;
    }

    @Override
    public void setLocation(float x, float y, float z) {
        base.setLocation(x, y, z);
    }

    @Override
    public Vector3f getLocation() {
        return base.getLocation();
    }

    @Override
    public void setRotation(Quaternion rotation) {
        base.setRotation(rotation);
    }

    @Override
    public Quaternion getRotation() {
        return base.getRotation();
    }

    @Override
    public Matrix4f getViewMatrix() {
        return base.getViewMatrix();
    }

    @Override
    public Matrix4f getProjectionMatrix() {
        return base.getProjectionMatrix();
    }

    @Override
    public Matrix4f getViewProjectionMatrix() {
        return base.getViewProjectionMatrix();
    }

    @Override
    public Camera.FrustumIntersect contains(BoundingVolume volume) {
        return base.contains(volume);
    }

    @Override
    public void setNearDistance(float near) {
        base.setNearDistance(near);
    }

    @Override
    public float getNearDistance() {
        return base.getNearDistance();
    }

    @Override
    public void setFarDistance(float far) {
        base.setFarDistance(far);
    }

    @Override
    public float getFarDistance() {
        return base.getFarDistance();
    }

    @Override
    public Vector3f getWorldCoordinates(Vector3f screenPosition, Vector3f store) {
        return base.getWorldCoordinates(screenPosition, store);
    }

    @Override
    public Vector3f getScreenCoordinates(Vector3f worldPosition, Vector3f store) {
        return base.getScreenCoordinates(worldPosition, store);
    }
}
