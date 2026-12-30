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
package com.jme3.profile;

import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.Statistics;
import com.jme3.mesh.shape.Quad;
import com.jme3.memory.MemoryAllocator;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.pipeline.graphics.ColorBlendAttachment;
import com.jme3.scene.CullHint;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.BaseColor;
import com.jme3.scene.properties.Blend;
import com.jme3.app.App;
import com.jme3.app.AppRunner;

import java.util.concurrent.CompletableFuture;

/**
 *  Displays the frame rate and renderer statistics in a GUI scene.
 *
 *  <p>The statistics are a root node of the scene given to the state,
 *  which should be rendered on top of everything else with a camera
 *  whose units are pixels, the origin at the bottom left corner, and
 *  y pointing up. The dark backgrounds behind the text are tagged
 *  {@link UnshadedTechnique#TAG}, so the scene must render that
 *  technique. How the text itself is drawn is up to the scene, as
 *  for any {@link BitmapText}.</p>
 *
 * @author Paul Speed
 */
public class StatsAppState implements App {

    private static final float DARKEN_WIDTH = 200;

    private final Scene guiScene;
    private final MemoryAllocator allocator;
    private final AssetManager assetManager;
    private final Statistics statistics;
    /** Completes once the font is loaded. */
    protected CompletableFuture<Void> loadingComplete;

    private boolean enabled = true;
    /** Unused. */
    protected boolean showSettings = true;
    private boolean showFps = true;
    private boolean showStats = true;
    private boolean darkenBehind = true;

    /** Time since the frame rate was last updated, in seconds. */
    protected float secondCounter = 0.0f;
    /** Frames since the frame rate was last updated. */
    protected int frameCounter = 0;
    private Node root;
    /** Frame rate text. */
    protected BitmapText fpsText;
    /** Statistics view. */
    protected StatsView statsView;
    /** Background behind the frame rate. */
    protected Node darkenFps;
    /** Background behind the statistics. */
    protected Node darkenStats;
    private Quad darkenMesh;

    /**
     * Creates the state.
     *
     * @param guiScene scene to display the statistics in
     * @param allocator allocates the buffers of the text and background meshes
     * @param assetManager loads the fonts
     * @param statistics renderer statistics to display
     */
    public StatsAppState(Scene guiScene, MemoryAllocator allocator, AssetManager assetManager, Statistics statistics) {
        this.guiScene = guiScene;
        this.allocator = allocator;
        this.assetManager = assetManager;
        this.statistics = statistics;
    }

    /**
     * Returns the frame rate text.
     *
     * @return the frame rate text, or null if the state is not initialized
     */
    public BitmapText getFpsText() {
        return fpsText;
    }

    /**
     * Returns the statistics view.
     *
     * @return the statistics view, or null if the state is not initialized
     */
    public StatsView getStatsView() {
        return statsView;
    }

    /**
     * Returns the second counter.
     *
     * @return second counter
     */
    public float getSecondCounter() {
        return secondCounter;
    }

    /**
     * Toggles the frame rate and statistics displays.
     */
    public void toggleStats() {
        setDisplayFps(!showFps);
        setDisplayStatView(!showStats);
    }

    /**
     * Shows or hides the frame rate.
     *
     * @param show true to show
     */
    public void setDisplayFps(boolean show) {
        showFps = show;
        refreshVisibility();
    }

    /**
     * Shows or hides the statistics.
     *
     * @param show true to show
     */
    public void setDisplayStatView(boolean show) {
        showStats = show;
        refreshVisibility();
    }

    /**
     * Sets whether a dark background is drawn behind the text.
     *
     * @param darkenBehind true to darken
     */
    public void setDarkenBehind(boolean darkenBehind) {
        this.darkenBehind = darkenBehind;
        refreshVisibility();
    }

    /**
     * Returns the darken behind flag.
     *
     * @return darken behind flag
     */
    public boolean isDarkenBehind() {
        return darkenBehind;
    }

    /**
     * Shows or hides all statistics. The frame rate is not counted while disabled.
     *
     * @param enabled true to show the statistics
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        refreshVisibility();
    }

    /**
     * Tests whether this is enabled.
     *
     * @return true if enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void initialize(AppRunner runner) {
        root = guiScene.createNode();
        root.makeRoot();

        loadingComplete = assetManager.loadImmutableAsync(new AssetKey<BitmapFont>("Interface/Fonts/Default.j3o")).thenAccept(f -> {
            loadFpsText(f);
            loadStatsView();
            loadDarken();
            refreshVisibility();
        });

    }

    /**
     * Attaches the frame rate text to the statistics' root.
     *
     * @param f font
     */
    protected void loadFpsText(BitmapFont f) {
        fpsText = guiScene.createNode(new BitmapText(f, allocator));
        fpsText.setText("Frames per second");
        fpsText.getNode().setTranslation(0, fpsText.getLineHeight(), 0);
        root.attachChild(fpsText.getNode());
    }

    /**
     * Attaches the statistics view to the statistics' root, above the frame rate text.
     */
    protected void loadStatsView() {
        statsView = guiScene.createNode(new StatsView(allocator, assetManager, statistics));
        // move it up so it appears above fps text
        statsView.getNode().setTranslation(0, fpsText.getLineHeight(), 0);
        root.attachChild(statsView.getNode());
    }

    /**
     * Attaches the dark backgrounds behind the frame rate text and the statistics view.
     */
    protected void loadDarken() {
        // one unit quad, scaled to the size of each background
        darkenMesh = new Quad(allocator, 1, 1);
        darkenFps = createDarken(fpsText.getLineHeight());
        darkenFps.setTranslation(0, 0, -1);
        darkenStats = createDarken(statsView.getHeight());
        darkenStats.setTranslation(0, fpsText.getHeight(), -1);
    }

    private Node createDarken(float height) {
        Node darken = guiScene.createNode();
        darken.setMesh(darkenMesh);
        darken.setTag(UnshadedTechnique.TAG);
        darken.set(BaseColor.class, new ColorRGBA(0, 0, 0, 0.5f));
        darken.set(Blend.class, new ColorBlendAttachment(ColorBlendAttachment.Mode.Alpha));
        darken.setScale(DARKEN_WIDTH, height, 1);
        root.attachChild(darken);
        return darken;
    }

    private void refreshVisibility() {
        if (statsView != null) {
            // statistics are only gathered while they are displayed
            statsView.setEnabled(enabled && showStats);
        }
        if (root == null) {
            // not yet initialized; applied in initialize()
            return;
        }
        root.setCullHint(enabled ? CullHint.Inherit : CullHint.Always);
        fpsText.getNode().setCullHint(cull(showFps));
        darkenFps.setCullHint(cull(showFps && darkenBehind));
        statsView.getNode().setCullHint(cull(showStats));
        darkenStats.setCullHint(cull(showStats && darkenBehind));
    }

    private static CullHint cull(boolean show) {
        return show ? CullHint.Inherit : CullHint.Always;
    }

    @Override
    public void update(AppRunner runner) {
        if (enabled && showFps && loadingComplete.isDone()) {
            secondCounter += runner.getTimer().getTimePerFrame();
            frameCounter++;
            if (secondCounter >= 1.0f) {
                int fps = (int) (frameCounter / secondCounter);
                fpsText.setText("Frames per second: " + fps);
                secondCounter = 0.0f;
                frameCounter = 0;
            }
        }
    }

    @Override
    public void requestClose(AppRunner runner) {}

    @Override
    public void destroy(AppRunner runner) {
        loadingComplete.join(); // wait for asset loading to complete
        // destroying the tree also destroys the text pages' buffers
        guiScene.destroyTree(root.getId());
        darkenMesh.getVertexBuffers().forEach(b -> b.getBuffer().destroy());
        darkenMesh.getIndexBuffer().getBuffer().destroy();
        root = darkenFps = darkenStats = null;
        fpsText = null;
        statsView = null;
        darkenMesh = null;
        secondCounter = 0.0f;
        frameCounter = 0;
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {}

}
