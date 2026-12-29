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

import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.camera.Camera;
import com.jme3.util.TempVars;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;

/**
 * This Control maintains a reference to a Camera,
 * which will be synched with the position (worldTranslation)
 * of the current node.
 * @author tim
 */
public class CameraControl implements Control {

    /**
     * Direction in which transforms are synced.
     */
    public static enum ControlDirection {

        /**
         * Means, that the Camera's transform is "copied"
         * to the Transform of the Node.
         */
        CameraToSpatial,
        /**
         * Means, that the Node's transform is "copied"
         * to the Transform of the Camera.
         */
        SpatialToCamera;
    }
    private Camera camera;
    private ControlDirection controlDir = ControlDirection.SpatialToCamera;
    private final Transform parentWorld = new Transform();

    /**
     * Creates a camera control.
     */
    public CameraControl() {
    }

    /**
     * Creates a control syncing the camera to the node.
     *
     * @param camera The Camera to be synced.
     */
    public CameraControl(Camera camera) {
        this.camera = camera;
    }

    /**
     * Creates a control.
     *
     * @param camera The Camera to be synced.
     * @param controlDir SpatialToCamera or CameraToSpatial
     */
    public CameraControl(Camera camera, ControlDirection controlDir) {
        this.camera = camera;
        this.controlDir = controlDir;
    }

    /**
     * Returns the camera.
     *
     * @return camera
     */
    public Camera getCamera() {
        return camera;
    }

    /**
     * Sets the camera.
     *
     * @param camera camera
     */
    public void setCamera(Camera camera) {
        this.camera = camera;
    }

    /**
     * Returns the control dir.
     *
     * @return control dir
     */
    public ControlDirection getControlDir() {
        return controlDir;
    }

    /**
     * Sets the control dir.
     *
     * @param controlDir control dir
     */
    public void setControlDir(ControlDirection controlDir) {
        this.controlDir = controlDir;
    }

    @Override
    public void update(Node node, float tpf) {
        if (camera == null) {
            return;
        }
        TempVars vars = TempVars.get();
        switch (controlDir) {
            case SpatialToCamera:
                camera.setLocation(node.getWorldTranslation(vars.vect1));
                camera.setRotation(node.getWorldRotation(vars.quat1));
                break;
            case CameraToSpatial:
                // Set the local transform so that the world transform would be equal to the camera's transform.
                Vector3f location = vars.vect1.set(camera.getLocation());
                Quaternion rotation = vars.quat1.set(camera.getRotation());
                Scene scene = node.getScene();
                int parent = scene.getParentId(node.getId());
                if (parent >= 0 && !scene.isIgnoreParentTransform(node.getId())) {
                    scene.getWorldTransform(parent, parentWorld);
                    parentWorld.transformInverseVector(location, location);
                    vars.quat2.set(parentWorld.getRotation()).inverseLocal().mult(rotation, rotation);
                }
                node.setTranslation(location);
                node.setRotation(rotation);
                break;
        }
        vars.release();
    }

}
