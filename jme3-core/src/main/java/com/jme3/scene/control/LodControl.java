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
package com.jme3.scene.control;

import com.jme3.bounding.BoundingBox;
import com.jme3.math.FastMath;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.camera.Camera;
import com.jme3.scene.Mesh;
import com.jme3.util.AreaUtils;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.scene.Controller;
import com.jme3.vulkan.scene.Node;

/**
 * Determines what Level of Detail a node should be, based on how many pixels
 * on the screen the node is taking up. The more pixels covered, the more
 * detailed the node should be. It calculates the area of the screen that the
 * node covers by using its bounding box. It asks the node's mesh for how many
 * triangles it has for each LOD, and uses that, along with the trisPerPixel
 * value, to determine what LOD it should be at. It requires the camera to do
 * this. The render method is called each time a viewport renders the scene
 * and will update the node's LOD if the camera has moved by a specified
 * amount.
 */
public class LodControl implements Controller {

    private float trisPerPixel = 1f;
    private float distTolerance = 1f;
    private float lastDistance = 0f;
    private int lastLevel = 0;
    private int numLevels;
    private int[] numTris;
    private Node node;
    // the mesh numTris was counted from, which is recounted if the node's mesh changes
    private Mesh lodMesh;
    private final BoundingBox worldBound = new BoundingBox();

    /**
     * Creates a new
     * <code>LodControl</code>.
     */
    public LodControl() {
    }

    /**
     * Returns the distance tolerance for changing LOD.
     *
     * @return the distance tolerance for changing LOD.
     *
     * @see #setDistTolerance(float)
     */
    public float getDistTolerance() {
        return distTolerance;
    }

    /**
     * Specifies the distance tolerance for changing the LOD level on the
     * node. The LOD level will only get changed if the node has moved
     * this distance beyond the current LOD level.
     *
     * @param distTolerance distance tolerance for changing LOD
     */
    public void setDistTolerance(float distTolerance) {
        this.distTolerance = distTolerance;
    }

    /**
     * Returns the triangles per pixel value.
     *
     * @return the triangles per pixel value.
     *
     * @see #setTrisPerPixel(float)
     */
    public float getTrisPerPixel() {
        return trisPerPixel;
    }

    /**
     * Sets the triangles per pixel value. The
     * <code>LodControl</code> will use this value as an error metric to
     * determine which LOD level to use based on the node's area on the
     * screen.
     *
     * @param trisPerPixel triangles per pixel
     */
    public void setTrisPerPixel(float trisPerPixel) {
        this.trisPerPixel = trisPerPixel;
    }

    @Override
    public void onAttached(Node node) {
        this.node = node;
        lastDistance = 0;
        lastLevel = 0;
    }

    @Override
    public void onDetached(Node node) {
        this.node = null;
        lodMesh = null;
        numLevels = 0;
        numTris = null;
    }

    @Override
    public void update(Node node, float tpf) {
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp) {
        if (node == null || !countTriangles()) {
            return;
        }

        node.getWorldBounds(worldBound);

        Camera cam = vp.getCamera();
        // near * top of the frustum: the projection's y scale is near / top, and is negated
        // when the projection flips y
        float near = cam.getNearDistance();
        float frustumTop = near / FastMath.abs(cam.getProjectionMatrix().m11);
        float atanNH = FastMath.atan(near * frustumTop);
        float ratio = (FastMath.PI / (8f * atanNH));
        float newDistance = worldBound.getCenter().distance(cam.getLocation()) / ratio;
        int level;

        if (Math.abs(newDistance - lastDistance) <= distTolerance) {
            level = lastLevel; // we haven't moved relative to the model, send the old measurement back.
        } else if (lastDistance > newDistance && lastLevel == 0) {
            level = lastLevel; // we're already at the lowest setting and we just got closer to the model, no need to keep trying.
        } else if (lastDistance < newDistance && lastLevel == numLevels - 1) {
            level = lastLevel; // we're already at the highest setting and we just got further from the model, no need to keep trying.
        } else {
            lastDistance = newDistance;

            // estimate area of polygon via bounding volume
            float area = AreaUtils.calcScreenArea(worldBound, lastDistance, vp.getOutputFrameBuffer().getArea().x);
            float trisToDraw = area * trisPerPixel;
            level = numLevels - 1;
            for (int i = numLevels; --i >= 0;) {
                if (trisToDraw - numTris[i] < 0) {
                    break;
                }
                level = i;
            }
            lastLevel = level;
        }
        // the level is applied by the mesh's LOD selector, set in countTriangles()
    }

    /**
     * Counts the triangles of each LOD level of the node's mesh, if the node's mesh is not the
     * one last counted.
     *
     * @return true if the node has a mesh with at least one LOD level
     */
    private boolean countTriangles() {
        Mesh mesh = node.hasMesh() ? node.getMesh() : null;
        if (mesh != lodMesh) {
            lodMesh = mesh;
            lastDistance = 0;
            lastLevel = 0;
            if (mesh != null) {
                numLevels = mesh.getNumLodLevels();
                numTris = new int[numLevels];
                for (int i = numLevels - 1; i >= 0; i--) {
                    numTris[i] = mesh.getIndexBuffer().getIndexCount(i) / 3;
                }
                mesh.setLodSelector((indices, ctx) -> lastLevel);
            } else {
                numLevels = 0;
                numTris = null;
            }
        }
        return numLevels > 0;
    }

}
