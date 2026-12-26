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
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.camera.Camera;
import com.jme3.renderer.camera.PerspectiveCamera;
import com.jme3.vulkan.scene.Scene;

/**
 * SpotLightShadowRenderer renders shadows for a spot light with standard shadow mapping: the
 * light's cone, out to the light's radius, is rendered into a single shadow map.
 *
 * @author Rémy Bouquet aka Nehon
 */
public class SpotLightShadowRenderer extends AbstractShadowRenderer {

    protected final PerspectiveCamera shadowCam = new PerspectiveCamera();
    protected Light light;
    private final Vector3f tempCenter = new Vector3f();

    /**
     * Create a SpotLightShadowRenderer This use standard shadow mapping
     *
     * @param shadowMapSize the size of the rendered shadowmaps (512,1024,2048,
     * etc...) The more quality, the fewer fps.
     */
    public SpotLightShadowRenderer(int shadowMapSize) {
        super(Light.Type.Spot, shadowMapSize, 1);
    }

    /**
     * return the light used to cast shadows
     *
     * @return the spot light, or null if none is set
     */
    public Light getLight() {
        return light;
    }

    /**
     * Sets the light to use to cast shadows
     *
     * @param light a spot light, or null to cast no shadows
     * @throws IllegalArgumentException if {@code light} is not a spot light
     */
    public void setLight(Light light) {
        this.light = checkLightType(light);
    }

    @Override
    protected void updateShadowCams(Scene scene, Camera viewCam) {
        shadowCam.setPerspective(light.getOuterAngle() * FastMath.RAD_TO_DEG * 2.0f, 1, 1f, light.getRadius());
        ShadowUtil.lookAlong(shadowCam, light.getDirection());
        shadowCam.setLocation(light.getPosition());
    }

    @Override
    protected Camera getShadowCam(int shadowMapIndex) {
        return shadowCam;
    }

    @Override
    protected void setShadowParameters(ShadowParameters parameters) {
        parameters.getLightPosition().set(light.getPosition());
        parameters.getLightDirection().set(light.getDirection());
    }

    /**
     * Tests the light's cone against the view frustum, through a sphere bounding it: centered
     * halfway along the cone's axis, and reaching the apex and the rim of its base.
     *
     * @param viewCam the viewing Camera to check against
     * @return true if a light is set, and its cone may intersect the view frustum
     */
    @Override
    protected boolean checkCulling(Camera viewCam) {
        if (light == null) {
            return false;
        }
        float range = light.getRadius();
        float tan = FastMath.tan(Math.min(light.getOuterAngle(), FastMath.HALF_PI * 0.99f));
        tempCenter.set(light.getDirection()).normalizeLocal().multLocal(range * 0.5f).addLocal(light.getPosition());
        float radius = range * FastMath.sqrt(0.25f + tan * tan);
        return isInView(tempCenter, radius, viewCam);
    }

}
