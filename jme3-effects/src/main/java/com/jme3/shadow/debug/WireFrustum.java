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
package com.jme3.shadow.debug;

import com.jme3.math.Vector3f;
import com.jme3.renderer.camera.Camera;
import com.jme3.shadow.ShadowUtil;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.mesh.BasicMesh;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.MeshBuffers;
import com.jme3.vulkan.mesh.VertexAttr;
import com.jme3.vulkan.pipeline.Topology;

/**
 * A specialized Mesh that renders a camera frustum as a wireframe.
 * This class is designed to visually represent
 * the viewing volume of a camera, which can be useful for debugging
 * or visualization purposes.
 * <p>
 * The frustum is defined by eight points: four for the near plane
 * and four for the far plane. These points are connected by lines
 * to form a wireframe cube-like structure.
 */
public class WireFrustum extends BasicMesh {

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
    }

    private final StructList<Vertex> vertices;

    /**
     * Constructs a new `WireFrustum` mesh using the specified frustum corner points.
     * The points should represent the 8 corners of the frustum.
     * The expected order of points is typically:
     * 0-3: Near plane (e.g., bottom-left, bottom-right, top-right, top-left)
     * 4-7: Far plane (e.g., bottom-left, bottom-right, top-right, top-left)
     *
     * @param allocator allocates the frustum's vertex and index buffers
     * @param points An array of 8 `Vector3f` objects representing the frustum's corners.
     * If the array is null or does not contain 8 points, an
     * `IllegalArgumentException` will be thrown.
     */
    public WireFrustum(MemoryAllocator allocator, Vector3f[] points) {
        vertices = MeshBuffers.createVertices(allocator, new Vertex(), 8);
        addVertexBuffer(vertices);
        setTopology(Topology.LineList);
        // The indices define 12 lines: 4 for near plane, 4 for far plane, and 4 connecting near to far.
        setIndexBuffer(MeshBuffers.createIndices(allocator,
                // Near plane
                0, 1,
                1, 2,
                2, 3,
                3, 0,

                // Far plane
                4, 5,
                5, 6,
                6, 7,
                7, 4,

                // Connecting lines (near to far)
                0, 4,
                1, 5,
                2, 6,
                3, 7));
        update(points);
    }

    /**
     * Updates the vertex positions of the existing `WireFrustum` mesh.
     * This is more efficient than creating a new `WireFrustum` instance
     * if only the frustum's position or orientation changes.
     *
     * @param points An array of 8 `Vector3f` objects representing the new frustum's corners.
     * If the array is null or does not contain 8 points, an
     * `IllegalArgumentException` will be thrown.
     */
    public void update(Vector3f[] points) {
        if (points == null || points.length != 8) {
            throw new IllegalArgumentException("Frustum points array must not be null and must contain 8 points.");
        }
        for (int i = 0; i < 8; i++) {
            vertices.index(i).position.getField().set(points[i]);
        }
        vertices.getBuffer().flushCache();
        updateBound();
    }

    /**
     * A static factory method to create a new `WireFrustum` mesh.
     * This method provides a cleaner way to instantiate a `WireFrustum`.
     *
     * @param allocator allocates the frustum's vertex and index buffers
     * @param points An array of 8 `Vector3f` objects representing the frustum's corners.
     * @return A new `WireFrustum` instance.
     */
    public static WireFrustum makeFrustum(MemoryAllocator allocator, Vector3f[] points) {
        return new WireFrustum(allocator, points);
    }

    /**
     * Creates a `WireFrustum` representing the viewing frustum of a given camera, relative to
     * the camera's location and with the camera looking down the Z axis.
     *
     * @param allocator allocates the frustum's vertex and index buffers
     * @param camera The `Camera` whose frustum is to be visualized.
     * @return A new `WireFrustum` instance.
     */
    public static WireFrustum makeFrustum(MemoryAllocator allocator, Camera camera) {
        Vector3f[] frustumCorners = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            frustumCorners[i] = new Vector3f();
        }

        ShadowUtil.updateFrustumPoints2(camera, frustumCorners);

        // express the corners in the camera's own frame (left = +X, up = +Y, direction = +Z),
        // as if the camera were at the origin looking down +Z
        Vector3f location = camera.getLocation();
        Vector3f left = camera.getLeft();
        Vector3f up = camera.getUp();
        Vector3f direction = camera.getDirection();
        Vector3f relative = new Vector3f();
        for (Vector3f corner : frustumCorners) {
            corner.subtract(location, relative);
            corner.set(relative.dot(left), relative.dot(up), relative.dot(direction));
        }

        return new WireFrustum(allocator, frustumCorners);
    }

}
