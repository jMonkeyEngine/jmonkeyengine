package com.jme3.camera;

import com.jme3.bounding.BoundingVolume;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;

/**
 * Plain {@link Camera} holding only a location, rotation and near and far distances. Extension
 * cameras build their projections on top of one.
 */
public class BaseCamera implements Camera {

    private final Vector3f location = new Vector3f();
    private final Quaternion rotation = new Quaternion();
    private float near = 1.0f;
    private float far = 2.0f;

    @Override
    public void setLocation(float x, float y, float z) {
        location.set(x, y, z);
    }

    @Override
    public void setRotation(Quaternion rotation) {
        this.rotation.set(rotation);
    }

    @Override
    public Vector3f getLocation() {
        return location;
    }

    @Override
    public Quaternion getRotation() {
        return rotation;
    }

    @Override
    public Matrix4f getViewMatrix() {
        return Matrix4f.IDENTITY;
    }

    @Override
    public Matrix4f getProjectionMatrix() {
        return Matrix4f.IDENTITY;
    }

    @Override
    public Matrix4f getViewProjectionMatrix() {
        return Matrix4f.IDENTITY;
    }

    @Override
    public Camera.FrustumIntersect contains(BoundingVolume volume) {
        return Camera.FrustumIntersect.Outside;
    }

    @Override
    public void setNearDistance(float near) {
        this.near = near;
    }

    @Override
    public float getNearDistance() {
        return near;
    }

    @Override
    public void setFarDistance(float far) {
        this.far = far;
    }

    @Override
    public float getFarDistance() {
        return far;
    }

    @Override
    public Vector3f getWorldCoordinates(Vector3f screenPosition, Vector3f store) {
        return Vector3f.storage(store).set(Vector3f.ZERO);
    }

    @Override
    public Vector3f getScreenCoordinates(Vector3f worldPosition, Vector3f store) {
        return Vector3f.storage(store).set(Vector3f.ZERO);
    }

}
