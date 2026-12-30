/*
 * Copyright (c) 2014 jMonkeyEngine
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

import com.jme3.input.InputManager;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.camera.ViewPortArea;
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructList;
import com.jme3.memory.MemoryAllocator;
import com.jme3.commands.Commands;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.mesh.BasicMesh;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.MeshBuffers;
import com.jme3.mesh.VertexAttr;
import com.jme3.pipeline.graphics.ColorBlendAttachment;
import com.jme3.scene.CullHint;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.Blend;
import com.jme3.app.App;
import com.jme3.app.AppRunner;
import com.jme3.input.KeyInput;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 *  Provides a basic profiling visualization that shows
 *  per-frame application-wide timings for update and
 *  rendering.
 *
 *  <p>The chart is a root node of a scene given to the state,
 *  which should be rendered on top of everything else with a camera
 *  whose units are pixels, the origin at the bottom left corner, and
 *  y pointing up, e.g. a GUI scene. Its nodes are tagged
 *  {@link UnshadedTechnique#TAG}, so the scene must render that
 *  technique.</p>
 *
 *  <p>The state ends a frame of its {@link #getProfiler() profiler}
 *  and starts the next each time it is updated, so it should be added
 *  to the runner before the apps it profiles, and
 *  {@link BasicProfiler#startRender()} should be called when rendering
 *  starts.</p>
 *
 * @author Paul Speed
 */
public class BasicProfilerState implements App {

    /** Input mapping name of the toggle key. */
    public static final String INPUT_MAPPING_PROFILER_TOGGLE = "BasicProfilerState_Toggle";

    private final Scene scene;
    private final MemoryAllocator allocator;
    private final ViewPortArea screen;
    private final InputManager inputManager;
    private final BasicProfiler profiler;
    private boolean enabled;
    private Node root;
    private Node graph;
    private Node background;
    private BackgroundMesh backgroundMesh;
    private float scale = 2;

    private final ProfilerKeyListener keyListener = new ProfilerKeyListener();

    /**
     * Creates the state, initially disabled.
     *
     * @param scene scene to display the chart in
     * @param allocator allocates the buffers of the chart's meshes
     * @param screen area the scene is rendered to; the chart shows as many frames as it is
     *               pixels wide when the state is enabled
     * @param inputManager input to register the toggle key with, or null for no input
     */
    public BasicProfilerState(Scene scene, MemoryAllocator allocator, ViewPortArea screen,
                              @Nullable InputManager inputManager) {
        this(scene, allocator, screen, inputManager, false);
    }

    /**
     * Creates the state.
     *
     * @param scene scene to display the chart in
     * @param allocator allocates the buffers of the chart's meshes
     * @param screen area the scene is rendered to; the chart shows as many frames as it is
     *               pixels wide when the state is enabled
     * @param inputManager input to register the toggle key with, or null for no input
     * @param enabled true to show the chart initially
     */
    public BasicProfilerState(Scene scene, MemoryAllocator allocator, ViewPortArea screen,
                              @Nullable InputManager inputManager, boolean enabled) {
        this.scene = scene;
        this.allocator = allocator;
        this.screen = screen;
        this.inputManager = inputManager;
        this.enabled = enabled;
        this.profiler = new BasicProfiler(allocator);
    }

    /**
     * Shows or hides the chart.
     */
    public void toggleProfiler() {
        setEnabled(!isEnabled());
    }

    /**
     * Returns the profiler.
     *
     * @return profiler
     */
    public BasicProfiler getProfiler() {
        return profiler;
    }

    /**
     *  Shows or hides the chart. When shown, the chart is set to
     *  show as many frames as the screen is pixels wide. The profiler
     *  keeps recording while the chart is hidden.
     *
     * @param enabled true to show the chart
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (root == null) {
            return;
        }
        if (enabled) {
            // Set the number of visible frames to the current width of the screen
            setFrameCount((int)screen.getWidth());
        }
        root.setCullHint(enabled ? CullHint.Inherit : CullHint.Always);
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
     *  Sets the vertical scale of the visualization where
     *  each unit is a millisecond.  Defaults to 2, ie: a
     *  single millisecond stretches two pixels high.
     * @param scale the scale
     */
    public void setGraphScale(float scale) {
        if (this.scale == scale) {
            return;
        }
        this.scale = scale;
        if (graph != null) {
            graph.setScale(1, scale, 1);
            background.setScale(1, scale, 1);
        }
    }

    /**
     * Returns the graph scale.
     *
     * @return graph scale
     */
    public float getGraphScale() {
        return scale;
    }

    /**
     *  Sets the number frames displayed and tracked.
     * @param count the number of frames
     */
    public void setFrameCount(int count) {
        if (profiler.getFrameCount() == count) {
            return;
        }
        profiler.setFrameCount(count);
        refreshBackground();
    }

    /**
     * Returns the number of frames tracked.
     *
     * @return frame count
     */
    public int getFrameCount() {
        return profiler.getFrameCount();
    }

    /**
     * Rebuilds the background behind the chart.
     */
    protected void refreshBackground() {
        if (backgroundMesh == null) {
            return;
        }
        int size = profiler.getFrameCount();
        float frameTime = 1000f / 60;
        backgroundMesh.update(size, frameTime);
    }

    @Override
    public void initialize(AppRunner runner) {
        root = scene.createNode();
        root.makeRoot();

        graph = scene.createNode();
        graph.setMesh(profiler.getMesh());
        graph.setTag(UnshadedTechnique.TAG);
        graph.setTranslation(0, 300, 0);
        graph.setScale(1, scale, 1);
        root.attachChild(graph);

        backgroundMesh = new BackgroundMesh(allocator);
        background = scene.createNode();
        background.setMesh(backgroundMesh);
        background.setTag(UnshadedTechnique.TAG);
        background.set(Blend.class, new ColorBlendAttachment(ColorBlendAttachment.Mode.Alpha));
        background.setTranslation(0, 300, -1);
        background.setScale(1, scale, 1);
        root.attachChild(background);

        refreshBackground();
        setEnabled(enabled);

        if (inputManager != null) {
            inputManager.addMapping(INPUT_MAPPING_PROFILER_TOGGLE, new KeyTrigger(KeyInput.KEY_F6));
            inputManager.addListener(keyListener, INPUT_MAPPING_PROFILER_TOGGLE);
        }
    }

    @Override
    public void update(AppRunner runner) {
        profiler.endFrame();
        profiler.startFrame();
    }

    @Override
    public void requestClose(AppRunner runner) {}

    @Override
    public void destroy(AppRunner runner) {
        if (inputManager != null) {
            if (inputManager.hasMapping(INPUT_MAPPING_PROFILER_TOGGLE)) {
                inputManager.deleteMapping(INPUT_MAPPING_PROFILER_TOGGLE);
            }
            inputManager.removeListener(keyListener);
        }
        scene.destroyTree(root.getId());
        profiler.destroyMesh();
        backgroundMesh.destroy();
        root = graph = background = null;
        backgroundMesh = null;
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {}

    private class ProfilerKeyListener implements ActionListener {
        @Override
        public void onAction(String name, boolean value, float tpf) {
            if (!value) {
                return;
            }
            toggleProfiler();
        }
    }

    private static class BackgroundMesh extends BasicMesh {

        private static final float[] colorData = {
            // first quad, within normal frame limits
            0, 1, 0, 0.25f,
            0, 1, 0, 0.25f,
            0, 0.25f, 0, 0.25f,
            0, 0.25f, 0, 0.25f,
            // second quad, dropped frames
            0.25f, 0, 0, 0.25f,
            0.25f, 0, 0, 0.25f,
            1, 0, 0, 0.25f,
            1, 0, 0, 0.25f,
            // third quad
            0, 0, 0, 0.5f,
            0, 0, 0, 0.5f,
            0, 0, 0, 0.5f,
            0, 0, 0, 0.5f
        };

        private static final int[] idxData = {
            0, 1, 2,
            0, 2, 3,
            4, 5, 6,
            4, 6, 7,
            8, 9, 10,
            8, 10, 11
        };

        private static final int VERTICES = colorData.length / 4;

        private final StructList<Vertex> vertices;
        private final Vector3f tempPos = new Vector3f();

        public BackgroundMesh(MemoryAllocator allocator) {
            vertices = MeshBuffers.createVertices(allocator, new Vertex(), VERTICES);
            addVertexBuffer(vertices);
            ColorRGBA color = new ColorRGBA();
            for (int i = 0; i < VERTICES; i++) {
                vertices.index(i).color.getField().set(color.set(colorData[i * 4], colorData[i * 4 + 1],
                        colorData[i * 4 + 2], colorData[i * 4 + 3]));
            }
            try (Commands.Session session = Commands.acquire()) {
                vertices.getBuffer().flushCache(session.get());
            }
            setIndexBuffer(MeshBuffers.createIndices(allocator, idxData));
        }

        public void update(int size, float frameTime) {
            float[] positions = {
                // first quad
                0, 0, 0,
                size, 0, 0,
                size, frameTime, 0,
                0, frameTime, 0,
                // second quad
                0, frameTime, 0,
                size, frameTime, 0,
                size, frameTime * 2, 0,
                0, frameTime * 2, 0,
                // A lower dark border just to frame the 'update' stats against bright backgrounds
                0, -2, 0,
                size, -2, 0,
                size, 0, 0,
                0, 0, 0
            };
            for (int i = 0; i < VERTICES; i++) {
                vertices.index(i).position.getField().set(tempPos.set(positions[i * 3], positions[i * 3 + 1],
                        positions[i * 3 + 2]));
            }
            try (Commands.Session session = Commands.acquire()) {
                vertices.getBuffer().flushCache(session.get());
            }
            updateBound();
        }

        void destroy() {
            vertices.getBuffer().destroy();
            getIndexBuffer().getBuffer().destroy();
        }

        private static class Vertex extends OptimalStruct {
            final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
            final VertexAttr<ColorField> color = add(new VertexAttr<>(CommonAttributes.color, new ColorField()));
        }

    }

}
