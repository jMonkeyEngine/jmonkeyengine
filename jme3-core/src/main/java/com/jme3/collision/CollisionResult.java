/*
 * Copyright (c) 2009-2020 jMonkeyEngine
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
package com.jme3.collision;

import com.jme3.math.Triangle;
import com.jme3.math.Vector3f;
import com.jme3.mesh.Mesh;
import com.jme3.scene.Node;

/**
 * A <code>CollisionResult</code> represents a single collision instance
 * between two {@link Collidable}. A collision check can result in many
 * collision instances (places where collision has occurred).
 *
 * @author Kirill Vainer
 */
public class CollisionResult implements Comparable<CollisionResult> {

    private Node geometry;
    private Vector3f contactPoint;
    private Vector3f contactNormal;
    private float distance;
    private int triangleIndex;

    /**
     * Creates a result of a collision with a triangle of a node's mesh.
     *
     * @param geometry node with a mesh
     * @param contactPoint contact point
     * @param distance distance to the contact
     * @param triangleIndex index of the triangle hit
     */
    public CollisionResult(Node geometry, Vector3f contactPoint, float distance, int triangleIndex) {
        assert geometry.hasMesh();
        this.geometry = geometry;
        this.contactPoint = contactPoint;
        this.distance = distance;
        this.triangleIndex = triangleIndex;
    }

    /**
     * Creates a result without a node.
     *
     * @param contactPoint contact point
     * @param distance distance to the contact
     */
    public CollisionResult(Vector3f contactPoint, float distance) {
        this.contactPoint = contactPoint;
        this.distance = distance;
    }

    /**
     * Creates a collision result.
     */
    public CollisionResult() {
    }

    /**
     * Sets the node collided with.
     *
     * @param geom node with a mesh
     */
    public void setGeometry(Node geom) {
        assert geom.hasMesh();
        this.geometry = geom;
    }

    /**
     * Sets the contact normal.
     *
     * @param norm contact normal
     */
    public void setContactNormal(Vector3f norm) {
        this.contactNormal = norm;
    }

    /**
     * Sets the contact point.
     *
     * @param point contact point
     */
    public void setContactPoint(Vector3f point) {
        this.contactPoint = point;
    }

    /**
     * Sets the distance.
     *
     * @param dist distance
     */
    public void setDistance(float dist) {
        this.distance = dist;
    }

    /**
     * Sets the triangle index.
     *
     * @param index triangle index
     */
    public void setTriangleIndex(int index) {
        this.triangleIndex = index;
    }

    /**
     * Returns the triangle hit, in model space.
     *
     * @param store triangle to store the result in, or null for a new one
     * @return the triangle
     */
    public Triangle getTriangle(Triangle store) {
        if (store == null)
            store = new Triangle();

        Mesh m = geometry.getMesh();
        m.getTriangle(triangleIndex, store);
        store.calculateCenter();
        store.calculateNormal();
        return store;
    }

    @Override
    public int compareTo(CollisionResult other) {
        return Float.compare(distance, other.distance);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof CollisionResult) {
            return ((CollisionResult) obj).compareTo(this) == 0;
        }
        return super.equals(obj);
    }

    @Override
    public int hashCode() {
        return Float.floatToIntBits(distance);
    }

    /**
     * Returns the contact point.
     *
     * @return contact point
     */
    public Vector3f getContactPoint() {
        return contactPoint;
    }

    /**
     * Returns the contact normal.
     *
     * @return contact normal
     */
    public Vector3f getContactNormal() {
        return contactNormal;
    }

    /**
     * Returns the distance.
     *
     * @return distance
     */
    public float getDistance() {
        return distance;
    }

    /**
     * Returns the geometry.
     *
     * @return geometry
     */
    public Node getGeometry() {
        return geometry;
    }

    /**
     * Returns the triangle index.
     *
     * @return triangle index
     */
    public int getTriangleIndex() {
        return triangleIndex;
    }

    @Override
    public String toString() {
        return "CollisionResult[geometry=" + geometry
                                + ", contactPoint=" + contactPoint
                                + ", contactNormal=" + contactNormal
                                + ", distance=" + distance
                                + ", triangleIndex=" + triangleIndex
                                + "]";
    }
}
