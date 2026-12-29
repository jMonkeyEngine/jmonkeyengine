/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.camera;

import com.jme3.bounding.BoundingVolume;
import com.jme3.math.*;
import com.jme3.util.TempVars;

/**
 * A standalone, purely mathematical class for doing camera-related computations.
 *
 * <p>Given input data such as location, orientation (direction, left, up),
 * and viewport settings, it can compute data necessary to render objects
 * with the graphics library. Two matrices are generated, the view matrix
 * transforms objects from world space into eye space, while the projection
 * matrix transforms objects from eye space into clip space.</p>
 *
 * <p>Another purpose of the camera class is to do frustum culling operations,
 * defined by six planes which define a 3D frustum shape, it is possible to
 * test if an object bounded by a mathematically defined volume is inside
 * the camera frustum, and thus to avoid rendering objects that are outside
 * the frustum
 * </p>
 *
 * A positional entity which defines how geometry is transformed from
 * world space to projection space for rasterization.
 *
 * <p>The primary function of a camera is to produce view and projection transform
 * matrices necessary to perform GPU rasterization. </p>
 *
 * @author Mark Powell
 * @author Joshua Slack
 */
public interface Camera {

    /**
     * The result of a culling check operation.
     * see {@link #contains(BoundingVolume)}
     */
    enum FrustumIntersect {
        /**
         * Defines a constant assigned to spatials that are completely outside
         * of this camera's view frustum.
         */
        Outside(false, true),
        /**
         * Defines a constant assigned to spatials that are completely inside
         * the camera's view frustum.
         */
        Inside(true, false),
        /**
         * Defines a constant assigned to spatials that are intersecting one of
         * the six planes that define the view frustum.
         */
        Intersects(true, true);

        private final boolean inside, outside;

        FrustumIntersect(boolean inside, boolean outside) {
            this.inside = inside;
            this.outside = outside;
        }

        /**
         * Returns the inside flag.
         *
         * @return inside flag
         */
        public boolean isInside() {
            return inside;
        }

        /**
         * Returns the outside flag.
         *
         * @return outside flag
         */
        public boolean isOutside() {
            return outside;
        }

    }

    /**
     * Sets the location.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @param z z coordinate
     */
    void setLocation(float x, float y, float z);

    /**
     * Returns the location.
     *
     * @return location
     */
    Vector3f getLocation();

    /**
     * Sets the rotation.
     *
     * @param rotation rotation
     */
    void setRotation(Quaternion rotation);

    /**
     * Returns the rotation.
     *
     * @return rotation
     */
    Quaternion getRotation();

    /**
     * Returns the view matrix, transforming world space to view space.
     *
     * @return view matrix
     */
    Matrix4f getViewMatrix();

    /**
     * Returns the projection matrix, transforming view space to clip space.
     *
     * @return projection matrix
     */
    Matrix4f getProjectionMatrix();

    /**
     * Returns the product of the projection and view matrices.
     *
     * @return view-projection matrix
     */
    Matrix4f getViewProjectionMatrix();

    /**
     * Tests a bounding volume against the view frustum.
     *
     * @param volume volume to test
     * @return whether the volume is inside, outside or intersecting the frustum
     */
    FrustumIntersect contains(BoundingVolume volume);

    /**
     * Sets the distance to the near plane.
     *
     * @param near near distance
     */
    void setNearDistance(float near);

    /**
     * Returns the distance to the near plane.
     *
     * @return near distance
     */
    float getNearDistance();

    /**
     * Sets the distance to the far plane.
     *
     * @param far far distance
     */
    void setFarDistance(float far);

    /**
     * Returns the distance to the far plane.
     *
     * @return far distance
     */
    float getFarDistance();

    /**
     * Converts a screen position to world coordinates.
     *
     * @param screenPosition screen x and y, with z the depth from 0 at the near plane to 1 at the
     *     far plane
     * @param store vector to store the result in, or null for a new one
     * @return world coordinates
     */
    Vector3f getWorldCoordinates(Vector3f screenPosition, Vector3f store);

    /**
     * Converts a screen position to world coordinates.
     *
     * @param screenPosition screen x and y, with z the depth from 0 at the near plane to 1 at the
     *     far plane
     * @return new world coordinates
     */
    default Vector3f getWorldCoordinates(Vector3f screenPosition) {
        return getWorldCoordinates(screenPosition, null);
    }

    /**
     * Converts world coordinates to a screen position.
     *
     * @param worldPosition world coordinates
     * @param store vector to store the result in, or null for a new one
     * @return screen x and y, with z the depth
     */
    Vector3f getScreenCoordinates(Vector3f worldPosition, Vector3f store);

    /**
     * Converts world coordinates to a screen position.
     *
     * @param worldPosition world coordinates
     * @return new screen position
     */
    default Vector3f getScreenCoordinates(Vector3f worldPosition) {
        return getScreenCoordinates(worldPosition, null);
    }

    /**
     * Sets the location.
     *
     * @param location location
     */
    default void setLocation(Vector3f location) {
        setLocation(location.x, location.y, location.z);
    }

    /**
     * Rotates the camera to look along a direction.
     *
     * @param direction view direction
     * @param up up direction
     */
    default void lookAtDirection(Vector3f direction, Vector3f up) {
        setRotation(getRotation().lookAt(direction, up));
    }

    /**
     * Rotates the camera to look at a position.
     *
     * @param position position to look at
     * @param up up direction
     */
    default void lookAt(Vector3f position, Vector3f up) {
        TempVars vars = TempVars.get();
        position.subtract(getLocation(), vars.vect1).normalizeLocal();
        lookAtDirection(vars.vect1, up);
        vars.release();
    }

    /**
     * Sets the rotation from the camera's axes.
     *
     * @param left left axis
     * @param up up axis
     * @param direction view direction
     */
    default void setAxes(Vector3f left, Vector3f up, Vector3f direction) {
        setRotation(getRotation().fromAxes(left, up, direction));
    }

    /**
     * Sets the location and rotation.
     *
     * @param location location
     * @param rotation rotation
     */
    default void setFrame(Vector3f location, Quaternion rotation) {
        setLocation(location.x, location.y, location.z);
        setRotation(rotation);
    }

    /**
     * Returns the location.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the location
     */
    default Vector3f getLocation(Vector3f store) {
        return Vector3f.storage(store).set(getLocation());
    }

    /**
     * Returns the rotation.
     *
     * @param store quaternion to store the result in, or null for a new one
     * @return the rotation
     */
    default Quaternion getRotation(Quaternion store) {
        return Quaternion.storage(store).set(getRotation());
    }

    /**
     * Returns the view direction.
     *
     * @return new vector
     */
    default Vector3f getDirection() {
        return getDirection(null);
    }

    /**
     * Returns the view direction.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the direction
     */
    default Vector3f getDirection(Vector3f store) {
        return getRotation().getRotationColumn(2, store);
    }

    /**
     * Returns the left axis.
     *
     * @return new vector
     */
    default Vector3f getLeft() {
        return getLeft(null);
    }

    /**
     * Returns the left axis.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the left axis
     */
    default Vector3f getLeft(Vector3f store) {
        return getRotation().getRotationColumn(0, store);
    }

    /**
     * Returns the up axis.
     *
     * @return new vector
     */
    default Vector3f getUp() {
        return getUp(null);
    }

    /**
     * Returns the up axis.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the up axis
     */
    default Vector3f getUp(Vector3f store) {
        return getRotation().getRotationColumn(1, store);
    }

    /**
     * Converts a view-space depth to a projected depth.
     *
     * @param viewZPos depth in view space
     * @return depth from 0 at the near plane to 1 at the far plane
     */
    default float getViewToProjectionZ(float viewZPos) {
        float far = getFarDistance();
        float near = getNearDistance();
        float a = far / (far - near);
        float b = far * near / (near - far);
        return a + b / viewZPos;
    }

    /**
     * Creates a ray from the camera through a screen position.
     *
     * @param pos screen position
     * @return new ray
     */
    default Ray screenPointToRay(Vector2f pos) {
        TempVars vars = TempVars.get();
        Vector3f nearPoint = vars.vect1;
        Vector3f farPoint = vars.vect2;

        // Get the world coordinates for the near and far points
        getWorldCoordinates(nearPoint.set(pos.x, pos.y, 0), nearPoint);
        getWorldCoordinates(farPoint.set(pos.x, pos.y, 1), farPoint);

        // Calculate direction and normalize
        Vector3f direction = farPoint.subtractLocal(nearPoint).normalizeLocal();
        Ray ray = new Ray(nearPoint, direction);

        vars.release();
        return ray;
    }

}
