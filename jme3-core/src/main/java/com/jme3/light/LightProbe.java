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
package com.jme3.light;

import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingSphere;
import com.jme3.bounding.BoundingVolume;
import com.jme3.export.*;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector3f;
import com.jme3.camera.Camera;
import com.jme3.image.Texture;
import com.jme3.util.TempVars;

import java.io.IOException;

/**
 * A LightProbe is not exactly a light. It holds environment map information used for Image Based Lighting.
 * This is used for indirect lighting in the Physically Based Rendering pipeline. Unlike
 * {@link Light lights}, probes are not part of a scene's {@link Lights}.
 * <p>
 * A light probe has a position in world space. This is the position from where the Environment Map are rendered.
 * There are two environment data structure  held by the LightProbe :
 * - The irradiance spherical harmonics factors (used for indirect diffuse lighting in the PBR pipeline).
 * - The prefiltered environment map (used for indirect specular lighting and reflection in the PBE pipeline).
 * Note that when instantiating the LightProbe, both of those structures are null.
 * To compute them see {@link com.jme3.environment.FastLightProbeFactory} and the
 * {@link com.jme3.environment.baker environment bakers}.
 * <p>
 * The light probe has an area of effect centered on its position.
 * <p>
 * A LightProbe will only be taken into account when it's marked as ready and enabled.
 * A light probe is ready when it has valid environment map data set.
 * <p>
 * The prefiltered map is a device texture, which is not saved: a loaded probe is not ready
 * until its map is baked again.
 *
 * @author nehon
 */
public class LightProbe implements Savable {

    /** Matrix with every element 0 except the last, which is -1. */
    public static final Matrix4f FALLBACK_MATRIX = new Matrix4f(
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1);

    private Vector3f[] shCoefficients;
    private Texture prefilteredEnvMap;
    private ProbeArea area = new SphereProbeArea(Vector3f.ZERO, 1.0f);
    private boolean ready = false;
    private boolean enabled = true;
    private Vector3f position = new Vector3f();
    private int nbMipMaps;

    /**
     * Creates a light probe.
     */
    public LightProbe() {
    }

    /**
     * Returns the prefiltered environment map texture.
     *
     * @return the prefiltered cube map, or null
     */
    public Texture getPrefilteredEnvMap() {
        return prefilteredEnvMap;
    }

    /**
     * Sets the prefiltered environment map, which the probe does not own.
     *
     * @param prefilteredEnvMap the prefiltered cube map, mip level {@code m} of {@code n}
     *                          filtered for the roughness {@code (m / (n - 1))²}
     */
    public void setPrefilteredMap(Texture prefilteredEnvMap) {
        this.prefilteredEnvMap = prefilteredEnvMap;
    }

    /**
     * Returns the data to send to the shader.
     * This is a column major matrix that is not a classic transform matrix, it's laid out in a particular way
     //   3x3 rot mat|
     //      0  1  2 |  3
     // 0 | ax bx cx | px | )
     // 1 | ay by cy | py | probe position
     // 2 | az bz cz | pz | )
     // --|----------|
     // 3 | sx sy sz   sp |    1/probe radius + nbMipMaps
     //    --scale--
     * <p>
     * (ax, ay, az) is the pitch rotation axis
     * (bx, by, bz) is the yaw rotation axis
     * (cx, cy, cz) is the roll rotation axis
     * Like in a standard 3x3 rotation matrix.
     * It's also the valid rotation matrix of the probe in world space.
     * Note that for the Sphere area setting the rotation is a waste of data.
     * <p>
     * (px, py, pz) is the position of the center of the probe in world space
     * Like in a valid 4x4 transform matrix.
     * <p>
     * (sx, sy, sy) is the extent of the probe ( the scale )
     * In a standard transform matrix the scale is applied to the rotation matrix part.
     * In the shader we need the rotation and the scale to be separated, doing this avoid to extract
     * the scale from a classic transform matrix in the shader
     * <p>
     * (sp) is a special entry, it contains the number of mip maps of the prefiltered env map
     * and the inverse radius of the probe (integer part is the mip count, fractional part 1/radius)
     *
     * @return the pre-existing matrix
     */
    public Matrix4f getUniformMatrix(){
        Matrix4f mat = area.getUniformMatrix();
        // setting the (sp) entry of the matrix
        mat.m33 = nbMipMaps + 1f / area.getRadius();
        return mat;
    }

    @Override
    public void write(JmeExporter ex) throws IOException {
        OutputCapsule oc = ex.getCapsule(this);
        oc.write(shCoefficients, "shCoeffs", null);
        oc.write(position, "position", null);
        oc.write(area, "area", new SphereProbeArea(Vector3f.ZERO, 1.0f));
        oc.write(nbMipMaps, "nbMipMaps", 0);
        oc.write(enabled, "enabled", true);
    }

    @Override
    public void read(JmeImporter im) throws IOException {
        InputCapsule ic = im.getCapsule(this);
        position = (Vector3f) ic.readSavable("position", new Vector3f());
        area = (ProbeArea) ic.readSavable("area", null);
        if (area == null) {
            // probes saved with bounds rather than an area get the default area
            area = new SphereProbeArea(Vector3f.ZERO, 1.0f);
        }
        area.setCenter(position);
        nbMipMaps = ic.readInt("nbMipMaps", 0);
        enabled = ic.readBoolean("enabled", true);
        Savable[] coeffs = ic.readSavableArray("shCoeffs", null);
        if (coeffs == null) {
            shCoefficients = null;
        } else {
            shCoefficients = new Vector3f[coeffs.length];
            for (int i = 0; i < coeffs.length; i++) {
                shCoefficients[i] = (Vector3f) coeffs[i];
            }
        }
        // the prefiltered map is not saved, so it must be baked again
        prefilteredEnvMap = null;
        ready = false;
    }

    /**
     * @return the bounding sphere of a spherical probe area
     * @deprecated use {@link #getArea()}
     */
    @Deprecated
    public BoundingVolume getBounds() {
        return new BoundingSphere(area.getRadius(), ((SphereProbeArea) area).getCenter());
    }

    /**
     * Returns the area.
     *
     * @return area
     */
    public ProbeArea getArea() {
        return area;
    }

    /**
     * Sets the area of effect of this probe, which is moved to the probe's position.
     *
     * @param area area of effect (not null)
     */
    public void setArea(ProbeArea area) {
        this.area = area;
        area.setCenter(position);
    }

    /**
     * Return true if the LightProbe is ready, meaning the Environment maps have
     * been loaded or rendered and are ready to be used by a material
     *
     * @return true if ready, otherwise false
     */
    public boolean isReady() {
        return ready;
    }

    /**
     * Don't call this method directly.
     * It's meant to be called by additional systems that will load or render
     * the Environment maps of the LightProbe
     *
     * @param ready the desired state (default=false)
     */
    public void setReady(boolean ready) {
        this.ready = ready;
    }

    /**
     * Tests whether this is enabled.
     *
     * @return true if enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets the enabled.
     *
     * @param enabled enabled
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the spherical harmonics coefficients, prepared for shaders with
     * {@link com.jme3.environment.baker.SphericalHarmonics#prepare}.
     *
     * @return the 9 coefficients, or null
     */
    public Vector3f[] getShCoeffs() {
        return shCoefficients;
    }

    /**
     * Sets the sh coeffs.
     *
     * @param shCoefficients sh coeffs
     */
    public void setShCoeffs(Vector3f[] shCoefficients) {
        this.shCoefficients = shCoefficients;
    }

    /**
     * Returns the position of the LightProbe in world space
     *
     * @return the world-space position
     */
    public Vector3f getPosition() {
        return position;
    }

    /**
     * Sets the position of the LightProbe in world space
     *
     * @param position the world-space position
     */
    public void setPosition(Vector3f position) {
        this.position.set(position);
        area.setCenter(position);
    }

    /**
     * Returns the nb mip maps.
     *
     * @return nb mip maps
     */
    public int getNbMipMaps() {
        return nbMipMaps;
    }

    /**
     * Sets the nb mip maps.
     *
     * @param nbMipMaps nb mip maps
     */
    public void setNbMipMaps(int nbMipMaps) {
        this.nbMipMaps = nbMipMaps;
    }

    /**
     * Tests whether the probe's area intersects a box.
     *
     * @param box box
     * @param vars temporary storage
     * @return true if they intersect
     */
    public boolean intersectsBox(BoundingBox box, TempVars vars) {
        return area.intersectsBox(box, vars);
    }

    /**
     * Tests whether the probe's area intersects a camera's frustum.
     *
     * @param camera camera
     * @param vars temporary storage
     * @return true if they intersect
     */
    public boolean intersectsFrustum(Camera camera, TempVars vars) {
        return area.intersectsFrustum(camera, vars);
    }

    /**
     * Tests whether the probe's area intersects a sphere.
     *
     * @param sphere sphere
     * @param vars temporary storage
     * @return true if they intersect
     */
    public boolean intersectsSphere(BoundingSphere sphere, TempVars vars) {
        return area.intersectsSphere(sphere, vars);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName()
                + "[position=" + position
                + ", area=" + area
                + ", enabled=" + enabled
                + "]";
    }

}
