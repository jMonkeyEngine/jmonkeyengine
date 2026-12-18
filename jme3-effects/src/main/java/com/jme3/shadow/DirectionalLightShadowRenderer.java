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
import com.jme3.renderer.camera.ParallelCamera;
import com.jme3.vulkan.scene.Scene;

/**
 * DirectionalLightShadowRenderer renderer use Parallel Split Shadow Mapping
 * technique (pssm)<br> It splits the view frustum in several parts and compute
 * a shadow map for each one.<br> splits are distributed so that the closer they
 * are from the camera, the smaller they are to maximize the resolution used of
 * the shadow map.<br> This results in a better quality shadow than standard
 * shadow mapping.<br> for more information on this read <a
 * href="https://developer.nvidia.com/gpugems/GPUGems3/gpugems3_ch10.html">https://developer.nvidia.com/gpugems/GPUGems3/gpugems3_ch10.html</a><br>
 * <p>
 * Each split's shadow camera is cropped to the casters and receivers in the split, the nodes
 * tagged {@value #CAST_TAG} and {@value #RECEIVE_TAG}.
 *
 * @author Rémy Bouquet aka Nehon
 */
public class DirectionalLightShadowRenderer extends AbstractShadowRenderer {

    protected float lambda = 0.65f;
    protected final ParallelCamera shadowCam = new ParallelCamera();
    protected final float[] splitsArray;
    protected Light light;
    protected final Vector3f[] points = new Vector3f[8];
    private boolean stabilize = true;
    // what the shadow maps are being rendered for, which each split's camera is fitted to
    private Scene scene;
    private Camera viewCam;

    /**
     * Creates a DirectionalLight shadow renderer. More info on the technique at <a
     * href="https://developer.nvidia.com/gpugems/GPUGems3/gpugems3_ch10.html">https://developer.nvidia.com/gpugems/GPUGems3/gpugems3_ch10.html</a>
     *
     * @param shadowMapSize the size of the rendered shadowmaps (512, 1024, 2048,
     *     etcetera)
     * @param nbSplits the number of shadow maps rendered (More shadow maps yield
     *     better quality, fewer fps.)
     * @throws IllegalArgumentException if {@code nbSplits} is not from 1 to 4
     */
    public DirectionalLightShadowRenderer(int shadowMapSize, int nbSplits) {
        super(Light.Type.Directional, shadowMapSize, nbSplits);
        splitsArray = new float[nbSplits + 1];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Vector3f();
        }
    }

    /**
     * return the light used to cast shadows
     *
     * @return the directional light, or null if none is set
     */
    public Light getLight() {
        return light;
    }

    /**
     * Sets the light to use to cast shadows
     *
     * @param light a directional light, or null to cast no shadows
     * @throws IllegalArgumentException if {@code light} is not directional
     */
    public void setLight(Light light) {
        this.light = checkLightType(light);
    }

    @Override
    protected void updateShadowCams(Scene scene, Camera viewCam) {

        this.scene = scene;
        this.viewCam = viewCam;

        float zFar = zFarOverride;
        if (zFar == 0) {
            zFar = viewCam.getFarDistance();
        }

        //We prevent computing the frustum points and splits with zeroed or negative near clip value
        float frustumNear = Math.max(viewCam.getNearDistance(), 0.001f);

        ShadowUtil.lookAlong(shadowCam, light.getDirection());

        PssmShadowUtil.updateFrustumSplits(splitsArray, frustumNear, zFar, lambda);
    }

    /**
     * Fits the shadow camera to the split of the view frustum the shadow map covers.
     */
    @Override
    protected Camera getShadowCam(int shadowMapIndex) {
        // update frustum points based on current camera and split
        ShadowUtil.updateFrustumPoints(viewCam, splitsArray[shadowMapIndex], splitsArray[shadowMapIndex + 1], 1.0f, points);

        //Updating shadow cam with current split frusta
        ShadowUtil.updateShadowCamera(scene, shadowCam, points, stabilize ? shadowMapSize : 0);

        return shadowCam;
    }

    @Override
    protected void setShadowParameters(ShadowParameters parameters) {
        // splits not rendered are left at 0, which no fragment is closer than
        parameters.getSplits().set(splitEnd(0), splitEnd(1), splitEnd(2), splitEnd(3));
        parameters.getLightDirection().set(light.getDirection());
    }

    /**
     * @param split index of a split
     * @return the distance the split ends at, or 0 if the split is not rendered
     */
    private float splitEnd(int split) {
        return split < nbShadowMaps ? splitsArray[split + 1] : 0f;
    }

    /**
     * returns the lambda parameter see #setLambda(float lambda)
     *
     * @return lambda
     */
    public float getLambda() {
        return lambda;
    }

    /**
     * Adjusts the partition of the shadow extend into shadow maps.
     * Lambda is usually between 0 and 1.
     * A low value gives a more linear partition,
     * resulting in consistent shadow quality over the extend,
     * but near shadows could look very jagged.
     * A high value gives a more logarithmic partition,
     * resulting in high quality for near shadows,
     * but quality decreases rapidly with distance.
     * The default value is 0.65 (the theoretical optimum).
     *
     * @param lambda the lambda value.
     */
    public void setLambda(float lambda) {
        this.lambda = lambda;
    }

    /**
     * @return true if stabilization is enabled
     */
    public boolean isEnabledStabilization() {
        return stabilize;
    }

    /**
     * Enables the stabilization of the shadow's edges. (default is true)
     * This prevents shadow edges from flickering when the camera moves.
     * However, it can lead to some loss of shadow quality in particular scenes.
     *
     * @param stabilize true to stabilize, false to disable stabilization
     */
    public void setEnabledStabilization(boolean stabilize) {
        this.stabilize = stabilize;
    }

    /**
     * Directional light are always in the view frustum
     *
     * @param viewCam a Camera to define the view frustum
     * @return true if a light is set
     */
    @Override
    protected boolean checkCulling(Camera viewCam) {
        return light != null;
    }
}
