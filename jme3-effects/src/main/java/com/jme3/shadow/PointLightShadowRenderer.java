/*
 * Copyright (c) 2009-2025 jMonkeyEngine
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
package com.jme3.shadow;

import com.jme3.light.Light;
import com.jme3.math.Vector3f;
import com.jme3.renderer.camera.Camera;
import com.jme3.renderer.camera.PerspectiveCamera;
import com.jme3.vulkan.scene.Scene;

/**
 * Renders shadows for a point light. This renderer uses six cameras,
 * one for each face of a cube map, to capture shadows from the point light's
 * perspective.
 * <p>
 * The light's surroundings are rendered into six shadow maps, one per face of a cube centered on
 * the light, out to the light's radius.
 *
 * @author Rémy Bouquet aka Nehon
 */
public class PointLightShadowRenderer extends AbstractShadowRenderer {

    /**
     * The fixed number of cameras used for rendering point light shadows (6 for a cube map).
     */
    public static final int CAM_NUMBER = 6;
    protected Light light;
    protected final PerspectiveCamera[] shadowCams = new PerspectiveCamera[CAM_NUMBER];
    protected static final Vector3f X_NEG = Vector3f.UNIT_X.mult(-1f);
    protected static final Vector3f Y_NEG = Vector3f.UNIT_Y.mult(-1f);
    protected static final Vector3f Z_NEG = Vector3f.UNIT_Z.mult(-1f);

    /**
     * Creates a new {@code PointLightShadowRenderer} instance.
     *
     * @param shadowMapSize The size of the rendered shadow maps (e.g., 512, 1024, 2048).
     * Higher values produce better quality shadows but may impact performance.
     */
    public PointLightShadowRenderer(int shadowMapSize) {
        super(Light.Type.Point, shadowMapSize, CAM_NUMBER);
        for (int i = 0; i < CAM_NUMBER; i++) {
            shadowCams[i] = new PerspectiveCamera();
        }
    }

    @Override
    protected void updateShadowCams(Scene scene, Camera viewCam) {

        // the order of the faces is the one ShadowLibrary picks shadow maps in

        shadowCams[0].setAxes(X_NEG, Z_NEG, Y_NEG); // bottom
        shadowCams[1].setAxes(X_NEG, Vector3f.UNIT_Z, Vector3f.UNIT_Y); // top
        shadowCams[2].setAxes(X_NEG, Vector3f.UNIT_Y, Z_NEG); // forward
        shadowCams[3].setAxes(Vector3f.UNIT_X, Vector3f.UNIT_Y, Vector3f.UNIT_Z); // backward
        shadowCams[4].setAxes(Vector3f.UNIT_Z, Vector3f.UNIT_Y, X_NEG); // left
        shadowCams[5].setAxes(Z_NEG, Vector3f.UNIT_Y, Vector3f.UNIT_X); // right

        for (PerspectiveCamera shadowCam : shadowCams) {
            shadowCam.setPerspective(90f, 1f, 0.1f, light.getRadius());
            shadowCam.setLocation(light.getPosition());
        }

    }

    @Override
    protected Camera getShadowCam(int shadowMapIndex) {
        return shadowCams[shadowMapIndex];
    }

    @Override
    protected void setShadowParameters(ShadowParameters parameters) {
        parameters.getLightPosition().set(light.getPosition());
    }

    /**
     * gets the point light used to cast shadows with this processor
     *
     * @return the point light, or null if none is set
     */
    public Light getLight() {
        return light;
    }

    /**
     * sets the light to use for casting shadows with this processor
     *
     * @param light the point light, or null to cast no shadows
     * @throws IllegalArgumentException if {@code light} is not a point light
     */
    public void setLight(Light light) {
        this.light = checkLightType(light);
    }

    /**
     *
     * @param viewCam a Camera to define the view frustum
     * @return true if a light is set, and the sphere it lights intersects the view frustum
     */
    @Override
    protected boolean checkCulling(Camera viewCam) {
        return light != null && isInView(light.getPosition(), light.getRadius(), viewCam);
    }
}
