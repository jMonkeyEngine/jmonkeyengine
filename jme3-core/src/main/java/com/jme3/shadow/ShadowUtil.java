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
package com.jme3.shadow;

import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingVolume;
import com.jme3.math.FastMath;
import com.jme3.math.Matrix4f;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.renderer.camera.Camera;
import com.jme3.renderer.camera.ParallelCamera;
import com.jme3.util.TempVars;
import com.jme3.vulkan.scene.Scene;

import java.util.List;

/**
 * Includes various useful shadow mapping functions.
 *
 * See <ul> <li><a
 * href="http://appsrv.cse.cuhk.edu.hk/~fzhang/pssm_vrcia/">http://appsrv.cse.cuhk.edu.hk/~fzhang/pssm_vrcia/</a></li>
 * <li><a
 * href="http://http.developer.nvidia.com/GPUGems3/gpugems3_ch10.html">http://http.developer.nvidia.com/GPUGems3/gpugems3_ch10.html</a></li>
 * </ul> for more info.
 */
public class ShadowUtil {

    // corners of the view volume in normalized device coordinates, bottom left first and
    // counterclockwise seen from the camera, near then far (Vulkan depth goes from 0 to 1)
    private static final float[][] NDC_CORNERS = {
            {-1, -1, 0}, {-1, 1, 0}, {1, 1, 0}, {1, -1, 0},
            {-1, -1, 1}, {-1, 1, 1}, {1, 1, 1}, {1, -1, 1}};

    /**
     * Margin in world units added around the shadow camera's crop, to keep casters lying on its
     * edges from being clipped.
     */
    private static final float CROP_MARGIN = 1f;

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private ShadowUtil() {
    }

    /**
     * Updates a points arrays with the frustum corners of the provided camera.
     *
     * @param viewCam the viewing Camera (not null, unaffected)
     * @param points storage for the corner coordinates (not null, length&ge;8,
     * modified): the near corners, then the far corners
     */
    public static void updateFrustumPoints2(Camera viewCam, Vector3f[] points) {
        Matrix4f inverse = viewCam.getViewProjectionMatrix().invert();
        TempVars vars = TempVars.get();
        for (int i = 0; i < 8; i++) {
            float[] c = NDC_CORNERS[i];
            float w = inverse.multProj(vars.vect1.set(c[0], c[1], c[2]), points[i]);
            points[i].divideLocal(w);
        }
        vars.release();
    }

    /**
     * Updates the points array to contain the frustum corners of the given
     * camera. The nearOverride and farOverride variables can be used to
     * override the camera's near/far values with own values.
     *
     * @param viewCam the viewing Camera (not null, unaffected)
     * @param nearOverride distance to the near plane (in world units)
     * @param farOverride distance to the far plane (in world units)
     * @param scale scale factor
     * @param points storage for the corner coordinates (not null, length&ge;8,
     * modified)
     */
    public static void updateFrustumPoints(Camera viewCam,
            float nearOverride,
            float farOverride,
            float scale,
            Vector3f[] points) {

        updateFrustumPoints2(viewCam, points);

        // slide each corner along its edge of the frustum, from the near corner to the far one,
        // to the given distances along the camera's direction
        TempVars vars = TempVars.get();
        Vector3f location = viewCam.getLocation();
        Vector3f dir = viewCam.getDirection(vars.vect1);
        Vector3f edge = vars.vect2;
        Vector3f near = vars.vect3;
        for (int i = 0; i < 4; i++) {
            Vector3f n = points[i];
            Vector3f f = points[i + 4];
            float nearDepth = n.subtract(location, near).dot(dir);
            float farDepth = f.subtract(location, near).dot(dir);
            edge.set(f).subtractLocal(n).divideLocal(farDepth - nearDepth);
            near.set(n);
            n.set(edge).multLocal(nearOverride - nearDepth).addLocal(near);
            f.set(edge).multLocal(farOverride - nearDepth).addLocal(near);
        }

        if (scale != 1.0f) {
            // find center of frustum
            Vector3f center = vars.vect4.zero();
            for (int i = 0; i < 8; i++) {
                center.addLocal(points[i]);
            }
            center.divideLocal(8f);

            Vector3f cDir = vars.vect5;
            for (int i = 0; i < 8; i++) {
                cDir.set(points[i]).subtractLocal(center);
                cDir.multLocal(scale - 1.0f);
                points[i].addLocal(cDir);
            }
        }
        vars.release();
    }

    /**
     * Computes the bounds of the nodes of {@code scene} carrying {@code tag} and a mesh,
     * transformed by {@code mat}.
     *
     * @param scene the scene, whose states are up to date
     * @param tag tag of the nodes to bound, e.g. {@value AbstractShadowRenderer#CAST_TAG}
     * @param mat a coordinate-transform matrix (not null, unaffected)
     * @return a new instance
     */
    public static BoundingBox computeUnionBound(Scene scene, String tag, Matrix4f mat) {
        BoundingBox bbox = new BoundingBox();
        BoundingBox world = new BoundingBox();
        TempVars vars = TempVars.get();
        for (int n : scene.hierarchyOrdered()) {
            if (!scene.hasTag(tag, n) || !scene.hasMesh(n)) {
                continue;
            }
            BoundingBox store = scene.getWorldBounds(n, world).transform(mat, vars.bbox);
            //Nehon : prevent NaN and infinity values to screw the final bounding box
            if (!Float.isNaN(store.getCenter().x) && !Float.isInfinite(store.getCenter().x)) {
                bbox.mergeLocal(store);
            }
        }
        vars.release();
        return bbox;
    }

    /**
     * Turns {@code cam} to look along {@code direction}, keeping its up vector as close to the
     * world's Y axis as it can, or to its Z axis if {@code direction} is close to the Y axis.
     *
     * @param cam the camera (not null, modified)
     * @param direction the direction to look along (not null, not zero, unaffected)
     */
    public static void lookAlong(Camera cam, Vector3f direction) {
        TempVars vars = TempVars.get();
        Vector3f dir = vars.vect1.set(direction).normalizeLocal();
        Vector3f up = FastMath.abs(dir.y) > 0.99f ? Vector3f.UNIT_Z : Vector3f.UNIT_Y;
        cam.lookAtDirection(dir, up);
        vars.release();
    }

    /**
     * Computes the bounds of multiple bounding volumes
     *
     * @param bv a list of bounding volumes (not null)
     * @return a new instance
     */
    public static BoundingBox computeUnionBound(List<BoundingVolume> bv) {
        BoundingBox bbox = new BoundingBox();
        for (int i = 0; i < bv.size(); i++) {
            BoundingVolume vol = bv.get(i);
            bbox.mergeLocal(vol);
        }
        return bbox;
    }

    /**
     * Compute bounds from an array of points
     *
     * @param pts an array of location vectors (not null, unaffected)
     * @param transform a coordinate transform
     * @return a new instance
     */
    public static BoundingBox computeBoundForPoints(Vector3f[] pts, Transform transform) {
        Vector3f min = new Vector3f(Vector3f.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Vector3f.NEGATIVE_INFINITY);
        Vector3f temp = new Vector3f();
        for (int i = 0; i < pts.length; i++) {
            transform.transformVector(pts[i], temp);

            min.minLocal(temp);
            max.maxLocal(temp);
        }
        Vector3f center = min.add(max).multLocal(0.5f);
        Vector3f extent = max.subtract(min).multLocal(0.5f);
        return new BoundingBox(center, extent.x, extent.y, extent.z);
    }

    /**
     * Compute bounds from an array of points
     *
     * @param pts an array of location vectors (not null, unaffected)
     * @param mat a coordinate-transform matrix (not null, unaffected)
     * @return a new BoundingBox
     */
    public static BoundingBox computeBoundForPoints(Vector3f[] pts, Matrix4f mat) {
        Vector3f min = new Vector3f(Vector3f.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Vector3f.NEGATIVE_INFINITY);
        TempVars vars = TempVars.get();
        Vector3f temp = vars.vect1;

        for (int i = 0; i < pts.length; i++) {
            float w = mat.multProj(pts[i], temp);

            temp.x /= w;
            temp.y /= w;
            temp.z /= w;

            min.minLocal(temp);
            max.maxLocal(temp);
        }
        vars.release();
        Vector3f center = min.add(max).multLocal(0.5f);
        Vector3f extent = max.subtract(min).multLocal(0.5f);
        //Nehon 08/18/2010 : Added an offset to the extend, to avoid banding artifacts when the frustums are aligned.
        return new BoundingBox(center, extent.x + 2.0f, extent.y + 2.0f, extent.z + 2.5f);
    }

    /**
     * Updates a parallel shadow camera, already turned toward the direction its light shines in,
     * to crop the part of the view frustum given by {@code points} that shadow casters may
     * shadow: the part covering both receivers and casters, from the casters nearest the light to
     * the receivers farthest from it. Casters are the nodes of {@code scene} tagged
     * {@value AbstractShadowRenderer#CAST_TAG} and receivers those tagged
     * {@value AbstractShadowRenderer#RECEIVE_TAG}, having a mesh. Without casters or receivers in
     * that part of the view, the whole part is cropped.
     * <p>
     * The camera keeps its rotation, is centered on the crop, and is given a symmetric frustum.
     *
     * @param scene the scene the shadows are rendered for, whose states are up to date
     * @param shadowCam the shadow camera (not null, modified)
     * @param points corners of the part of the view frustum to crop (not null, length&ge;8,
     * unaffected)
     * @param shadowMapSize the size of each edge of the shadow map (in pixels), to stabilize the
     * crop with, keeping shadow edges from flickering as the camera moves, or 0 not to stabilize it
     */
    public static void updateShadowCamera(Scene scene, ParallelCamera shadowCam, Vector3f[] points,
            float shadowMapSize) {

        TempVars vars = TempVars.get();
        Vector3f[] axes = {shadowCam.getLeft(vars.vect1), shadowCam.getUp(vars.vect2),
                shadowCam.getDirection(vars.vect3)};

        // bounds along the camera's left, up and direction axes
        float[] split = emptyBounds();
        for (int i = 0; i < 8; i++) {
            for (int a = 0; a < 3; a++) {
                include(split, a, points[i].dot(axes[a]), 0);
            }
        }
        float[] casters = emptyBounds();
        float[] receivers = emptyBounds();
        int casterCount = 0, receiverCount = 0;
        float[] node = new float[6];
        BoundingBox box = vars.bbox;
        Vector3f center = vars.vect4;
        Vector3f extent = vars.vect5;

        for (int n : scene.hierarchyOrdered()) {
            boolean cast = scene.hasTag(AbstractShadowRenderer.CAST_TAG, n);
            boolean receive = scene.hasTag(AbstractShadowRenderer.RECEIVE_TAG, n);
            if (!(cast || receive) || !scene.hasMesh(n)) {
                continue;
            }
            scene.getWorldBounds(n, box);
            box.getCenter(center);
            box.getExtent(extent);
            for (int a = 0; a < 3; a++) {
                Vector3f axis = axes[a];
                float c = center.dot(axis);
                float e = FastMath.abs(extent.x * axis.x) + FastMath.abs(extent.y * axis.y)
                        + FastMath.abs(extent.z * axis.z);
                node[a * 2] = c - e;
                node[a * 2 + 1] = c + e;
            }
            // nodes beside this part of the view neither shadow nor are shadowed in it
            if (!overlaps(node, split, 0) || !overlaps(node, split, 1)) {
                continue;
            }
            if (receive && overlaps(node, split, 2)) {
                merge(receivers, node);
                receiverCount++;
            }
            // casters anywhere between the light and the far end of this part may shadow it
            if (cast && node[4] <= split[5]) {
                merge(casters, node);
                casterCount++;
            }
        }

        float[] crop = split.clone();
        if (casterCount > 0 && receiverCount > 0) {
            //Nehon 08/18/2010 this is to avoid shadow bleeding when the ground is set to only receive shadows
            float pad = casterCount != receiverCount ? 2.0f : 0f;
            for (int a = 0; a < 2; a++) {
                crop[a * 2] = Math.max(Math.max(casters[a * 2] - pad, receivers[a * 2]), split[a * 2]);
                crop[a * 2 + 1] = Math.min(Math.min(casters[a * 2 + 1] + pad, receivers[a * 2 + 1]), split[a * 2 + 1]);
            }
            crop[4] = Math.min(casters[4] - pad, split[4]);
            crop[5] = Math.min(receivers[5], split[5]);
        }

        float halfWidth = Math.max((crop[1] - crop[0]) * 0.5f, 0f) + CROP_MARGIN;
        float halfHeight = Math.max((crop[3] - crop[2]) * 0.5f, 0f) + CROP_MARGIN;
        float centerX = (crop[0] + crop[1]) * 0.5f;
        float centerY = (crop[2] + crop[3]) * 0.5f;

        //Shadow map stabilization approximation from shaderX 7
        //from Practical Cascaded Shadow maps adapted to PSSM
        if (shadowMapSize > 0) {
            // scale stabilization: the crop only grows by steps
            float scaleQuantizer = 0.1f;
            halfWidth = FastMath.ceil(halfWidth * scaleQuantizer) / scaleQuantizer;
            halfHeight = FastMath.ceil(halfHeight * scaleQuantizer) / scaleQuantizer;
            // offset stabilization: the crop only moves by whole texels
            float texelX = halfWidth * 2f / shadowMapSize;
            float texelY = halfHeight * 2f / shadowMapSize;
            centerX = FastMath.ceil(centerX / texelX) * texelX;
            centerY = FastMath.ceil(centerY / texelY) * texelY;
        }

        float near = crop[4] - CROP_MARGIN;
        float far = Math.max(crop[5], crop[4]) + CROP_MARGIN;
        shadowCam.setLocation(axes[0].mult(centerX).addLocal(axes[1].mult(centerY)).addLocal(axes[2].mult(near)));
        ParallelCamera.Frustum frustum = shadowCam.getFrustum();
        frustum.setHorizontal(halfWidth);
        frustum.setVertical(halfHeight);
        shadowCam.setNearDistance(0f);
        shadowCam.setFarDistance(far - near);
        vars.release();
    }

    private static float[] emptyBounds() {
        return new float[] {Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY};
    }

    private static void include(float[] bounds, int axis, float value, float extent) {
        bounds[axis * 2] = Math.min(bounds[axis * 2], value - extent);
        bounds[axis * 2 + 1] = Math.max(bounds[axis * 2 + 1], value + extent);
    }

    private static boolean overlaps(float[] a, float[] b, int axis) {
        return a[axis * 2] <= b[axis * 2 + 1] && a[axis * 2 + 1] >= b[axis * 2];
    }

    private static void merge(float[] bounds, float[] other) {
        for (int a = 0; a < 3; a++) {
            include(bounds, a, other[a * 2], 0);
            include(bounds, a, other[a * 2 + 1], 0);
        }
    }

}
