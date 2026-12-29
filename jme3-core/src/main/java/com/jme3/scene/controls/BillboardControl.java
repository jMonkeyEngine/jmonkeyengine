/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
package com.jme3.scene.controls;

import com.jme3.math.FastMath;
import com.jme3.math.Matrix3f;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.camera.ViewPort;
import com.jme3.camera.Camera;
import com.jme3.commands.CommandBuffer;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;

/**
 * Rotates its node to face the camera of each viewport rendering the scene. The node's
 * transform is brought up to date right away, so the viewport culls and draws the node with
 * its new rotation.
 */
public class BillboardControl extends AbstractControl {

    private final Matrix3f orient = new Matrix3f();
    private final Vector3f look = new Vector3f();
    private final Vector3f left = new Vector3f();
    private final Quaternion rotation = new Quaternion();
    private final Quaternion parentRotation = new Quaternion();
    private final Vector3f worldTranslation = new Vector3f();
    private final Vector3f worldScale = new Vector3f();
    private Alignment alignment;

    /**
     * Determines how the billboard is aligned to the screen/camera.
     */
    public enum Alignment {
        /**
         * Aligns this Billboard to the screen.
         */
        Screen,

        /**
         * Aligns this Billboard to the camera position.
         */
        Camera,

        /**
          * Aligns this Billboard to the screen, but keeps the Y axis fixed.
          */
        AxialY,

        /**
         * Aligns this Billboard to the screen, but keeps the Z axis fixed.
         */
        AxialZ;
    }

    /**
     * Creates a billboard control.
     */
    public BillboardControl() {
        this(Alignment.Screen);
    }

    /**
     * Creates a billboard control.
     *
     * @param alignment how the node is rotated to face the camera
     */
    public BillboardControl(Alignment alignment) {
        this.alignment = alignment;
    }

    @Override
    protected void attached() {
    }

    @Override
    protected void detached() {
    }

    @Override
    public void update(Node node, float tpf) {
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp) {
        rotateBillboard(vp.getCamera());
    }

    private void fixRefreshFlags() {
        // the viewport culls and draws right after this, so the new rotation must reach the
        // world transforms and bounds now
        node.getScene().updateStates(node.getId());
    }

    /**
     * Gets the world rotation of the node's parent, or identity if the node does not inherit
     * its parent's transform.
     */
    private Quaternion getParentWorldRotation() {
        Scene scene = node.getScene();
        int parent = scene.getParentId(node.getId());
        if (parent < 0 || scene.isIgnoreParentTransform(node.getId())) {
            parentRotation.loadIdentity();
            return parentRotation;
        }
        return scene.getWorldRotation(parent, parentRotation);
    }

    /**
     * rotate the billboard based on the type set
     *
     * @param cam
     *            Camera
     */
    private void rotateBillboard(Camera cam) {
        switch (alignment) {
            case AxialY:
                rotateAxial(cam, Vector3f.UNIT_Y);
                break;
            case AxialZ:
                rotateAxial(cam, Vector3f.UNIT_Z);
                break;
            case Screen:
                rotateScreenAligned(cam);
                break;
            case Camera:
                rotateCameraAligned(cam);
                break;
        }
    }

    /**
     * Aligns this Billboard so that it points to the camera position.
     *
     * @param camera
     *            Camera
     */
    private void rotateCameraAligned(Camera camera) {
        look.set(camera.getLocation()).subtractLocal(
                node.getWorldTranslation(worldTranslation));
        // co-opt left for our own purposes.
        Vector3f xzp = left;
        // The xzp vector is the projection of the look vector on the xz plane
        xzp.set(look.x, 0, look.z);

        // check for undefined rotation...
        if (xzp.equals(Vector3f.ZERO)) {
            return;
        }

        look.normalizeLocal();
        xzp.normalizeLocal();
        float cosp = look.dot(xzp);

        // compute the local orientation matrix for the billboard
        orient.set(0, 0, xzp.z);
        orient.set(0, 1, xzp.x * -look.y);
        orient.set(0, 2, xzp.x * cosp);
        orient.set(1, 0, 0);
        orient.set(1, 1, cosp);
        orient.set(1, 2, look.y);
        orient.set(2, 0, -xzp.x);
        orient.set(2, 1, xzp.z * -look.y);
        orient.set(2, 2, xzp.z * cosp);

        // The billboard must be oriented to face the camera before it is
        // transformed into the world.
        node.setRotation(rotation.fromRotationMatrix(orient));
        fixRefreshFlags();
    }

    /**
     * Rotates the billboard so it points directly opposite the direction the
     * camera is facing.
     *
     * @param camera
     *            Camera
     */
    private void rotateScreenAligned(Camera camera) {
        // co-opt diff for our in direction:
        camera.getDirection(look).negateLocal();
        // co-opt loc for our left direction:
        camera.getLeft(left).negateLocal();
        orient.fromAxes(left, camera.getUp(), look);
        rotation.fromRotationMatrix(orient);
        // cancel the parent's rotation, so the world rotation faces the screen
        Quaternion parent = getParentWorldRotation();
        if (!parent.isIdentity()) {
            parent.inverseLocal().mult(rotation, rotation);
            rotation.normalizeLocal();
        }
        node.setRotation(rotation);
        fixRefreshFlags();
    }

    /**
     * Rotate the billboard towards the camera, but keeping a given axis fixed.
     *
     * @param camera
     *            Camera
     */
    private void rotateAxial(Camera camera, Vector3f axis) {
        // Compute the additional rotation required for the billboard to face
        // the camera. To do this, the camera must be inverse-transformed into
        // the model space of the billboard.
        look.set(camera.getLocation()).subtractLocal(
                node.getWorldTranslation(worldTranslation));
        getParentWorldRotation().mult(look, left); // co-opt left for our own purposes.
        node.getWorldScale(worldScale);
        left.x *= 1.0f / worldScale.x;
        left.y *= 1.0f / worldScale.y;
        left.z *= 1.0f / worldScale.z;

        // squared length of the camera projection in the xz-plane
        float lengthSquared = left.x * left.x + left.z * left.z;
        if (lengthSquared < FastMath.FLT_EPSILON) {
            // camera on the billboard axis, rotation not defined
            return;
        }

        // unitize the projection
        float invLength = FastMath.invSqrt(lengthSquared);
        if (axis.y == 1) {
            left.x *= invLength;
            left.y = 0.0f;
            left.z *= invLength;

            // compute the local orientation matrix for the billboard
            orient.set(0, 0, left.z);
            orient.set(0, 1, 0);
            orient.set(0, 2, left.x);
            orient.set(1, 0, 0);
            orient.set(1, 1, 1);
            orient.set(1, 2, 0);
            orient.set(2, 0, -left.x);
            orient.set(2, 1, 0);
            orient.set(2, 2, left.z);
        } else if (axis.z == 1) {
            left.x *= invLength;
            left.y *= invLength;
            left.z = 0.0f;

            // compute the local orientation matrix for the billboard
            orient.set(0, 0, left.y);
            orient.set(0, 1, left.x);
            orient.set(0, 2, 0);
            orient.set(1, 0, -left.y);
            orient.set(1, 1, left.x);
            orient.set(1, 2, 0);
            orient.set(2, 0, 0);
            orient.set(2, 1, 0);
            orient.set(2, 2, 1);
        }

        // The billboard must be oriented to face the camera before it is
        // transformed into the world.
        node.setRotation(rotation.fromRotationMatrix(orient));
        fixRefreshFlags();
    }

    /**
     * Returns the alignment this Billboard is set too.
     *
     * @return The alignment of rotation, AxialY, AxialZ, Camera or Screen.
     */
    public Alignment getAlignment() {
        return alignment;
    }

    /**
     * Sets the type of rotation this Billboard will have. The alignment can
     * be Camera, Screen, AxialY, or AxialZ. Invalid alignments will
     * assume no billboard rotation.
     *
     * @param alignment the desired alignment (Camera/Screen/AxialY/AxialZ)
     */
    public void setAlignment(Alignment alignment) {
        this.alignment = alignment;
    }

}
