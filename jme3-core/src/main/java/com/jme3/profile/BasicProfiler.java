/*
 * Copyright (c) 2014-2021 jMonkeyEngine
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

package com.jme3.profile;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.memory.MemoryAllocator;
import com.jme3.commands.Commands;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.MeshBuffers;
import com.jme3.mesh.VertexAttr;
import com.jme3.pipeline.Topology;

/**
 *  Collects two per-frame application-wide timings for update versus
 *  render and uses them to create a bar chart style Mesh.
 *  The number of frames displayed and the update interval
 *  can be specified.  The chart Mesh is in 'milliseconds'
 *  and can be scaled up or down as required.
 *
 *  <p>Each frame is divided by {@link #startFrame()},
 *  {@link #startRender()} and {@link #endFrame()}: update time runs
 *  from the start of the frame to the start of rendering, and render
 *  time from there to the end of the frame. {@link BasicProfilerState}
 *  starts and ends frames itself, so only the start of rendering needs
 *  marking.</p>
 *
 *  <p>Each column of the chart represents a single frames
 *  timing.  Yellow represents the time it takes to
 *  perform all non-rendering activities (running enqueued
 *  tasks, updating apps and the scene, etc) while
 *  the cyan portion represents the rendering time.</p>
 *
 *  <p>When the end of the chart is reached, the current
 *  frame cycles back around to the beginning.</p>
 *
 * @author Paul Speed
 */
public class BasicProfiler {

    private final MemoryAllocator allocator;
    private int size;
    private int frameIndex = 0;
    private long[] frames;
    private long startTime = -1;
    private long renderTime = -1;
    private long updateInterval = 1000000L; // once a millisecond
    private long lastUpdate = 0;

    private BasicMesh mesh;
    private StructList<Vertex> vertices;
    private final Vector3f tempPos = new Vector3f();
    private final ColorRGBA tempColor = new ColorRGBA();

    /**
     * Creates a profiler tracking 1280 frames.
     *
     * @param allocator allocates the chart mesh's buffers
     */
    public BasicProfiler(MemoryAllocator allocator) {
        this(allocator, 1280);
    }

    /**
     * Creates a profiler.
     *
     * @param allocator allocates the chart mesh's buffers
     * @param size number of frames to display and track
     */
    public BasicProfiler(MemoryAllocator allocator, int size) {
        this.allocator = allocator;
        setFrameCount(size);
    }

    /**
     *  Sets the number of frames to display and track.  By default,
     *  this is 1280.
     *
     * @param size the desired number of frames (&ge;0, default=1280)
     */
    public final void setFrameCount(int size) {
        if (this.size == size) {
            return;
        }

        this.size = size;
        this.frames = new long[size * 2];

        if (frameIndex >= size) {
            frameIndex = 0;
        }

        if (mesh != null) {
            resizeMesh();
        }
    }

    /**
     * Returns the frame count.
     *
     * @return frame count
     */
    public int getFrameCount() {
        return size;
    }

    /**
     *  Sets the number of nanoseconds to wait before updating the
     *  mesh.  By default, this is once a millisecond, i.e. 1000000 nanoseconds.
     *
     * @param nanos the desired update interval (in nanoseconds, default=1e6)
     */
    public void setUpdateInterval(long nanos) {
        this.updateInterval = nanos;
    }

    /**
     * Returns the update interval.
     *
     * @return update interval
     */
    public long getUpdateInterval() {
        return updateInterval;
    }

    /**
     *  Returns the mesh that contains the bar chart of tracked frame
     *  timings, creating it if it does not exist.
     *
     * @return the chart mesh
     */
    public BasicMesh getMesh() {
        if (mesh == null) {
            mesh = new BasicMesh();
            // two lines per frame: update time, then render time stacked on it
            mesh.setTopology(Topology.LineList);
            vertices = MeshBuffers.createVertices(allocator, new Vertex(), size * 4);
            mesh.addVertexBuffer(vertices);
            resizeMesh();
        }
        return mesh;
    }

    /**
     *  Destroys the chart mesh's buffers. The next call to
     *  {@link #getMesh()} creates a new mesh.
     */
    public void destroyMesh() {
        if (mesh != null) {
            vertices.getBuffer().destroy();
            mesh = null;
            vertices = null;
        }
    }

    private void resizeMesh() {
        // cleared first, so growing does not copy the old contents
        vertices.clear();
        vertices.ensureLength(size * 4);
        for (int i = 0; i < size; i++) {
            // For each index we add 4 colors, one for each line
            // endpoint for two layers.
            int vert = i * 4;
            vertices.index(vert).color.getField().set(tempColor.set(0.5f, 0.5f, 0, 1));
            vertices.index(vert + 1).color.getField().set(tempColor.set(1, 1, 0, 1));
            vertices.index(vert + 2).color.getField().set(tempColor.set(0, 0.5f, 0.5f, 1));
            vertices.index(vert + 3).color.getField().set(tempColor.set(0, 1, 1, 1));
        }
        updateMesh();
    }

    /**
     * Rewrites the chart mesh from the recorded frame times.
     */
    protected void updateMesh() {
        if (mesh == null) {
            return;
        }
        float scale = 1 / 1000000f; // scaled to ms as pixels
        for (int i = 0; i < size; i++) {
            float t1 = frames[i * 2] * scale;
            float t2 = frames[i * 2 + 1] * scale;
            int vert = i * 4;
            vertices.index(vert).position.getField().set(tempPos.set(i, 0, 0));
            vertices.index(vert + 1).position.getField().set(tempPos.set(i, t1, 0));
            vertices.index(vert + 2).position.getField().set(tempPos.set(i, t1, 0));
            vertices.index(vert + 3).position.getField().set(tempPos.set(i, t2, 0));
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }
        mesh.updateBound();
    }

    /**
     *  Starts a frame, and its update time.
     */
    public void startFrame() {
        startTime = System.nanoTime();
        renderTime = -1;
    }

    /**
     *  Ends the frame's update time, and starts its render time.
     *  Does nothing if no frame is started.
     */
    public void startRender() {
        if (startTime >= 0) {
            renderTime = System.nanoTime();
        }
    }

    /**
     *  Ends the frame and records its timings. If rendering was not
     *  {@link #startRender() started}, the whole frame counts as update
     *  time. Does nothing if no frame is started.
     */
    public void endFrame() {
        if (startTime < 0) {
            return;
        }
        long time = System.nanoTime();
        long render = renderTime >= 0 ? renderTime : time;
        frames[frameIndex * 2] = render - startTime;
        frames[frameIndex * 2 + 1] = time - render;
        frameIndex++;
        if (frameIndex >= size) {
            frameIndex = 0;
        }
        if (startTime - lastUpdate > updateInterval) {
            updateMesh();
            lastUpdate = startTime;
        }
        startTime = -1;
        renderTime = -1;
    }

    private static class Vertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<ColorField> color = add(new VertexAttr<>(CommonAttributes.color, new ColorField()));
    }

}
