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
import com.jme3.renderer.Statistics;
import com.jme3.memory.MemoryAllocator;
import com.jme3.scene.AbstractNodeType;
import com.jme3.scene.CullHint;
import com.jme3.scene.properties.BucketHint;

import java.util.concurrent.CompletableFuture;

/**
 * Node displaying renderer statistics as text.
 */
public class StatsView extends AbstractNodeType {

    private final MemoryAllocator allocator;
    private final AssetManager assetManager;
    private final Statistics stats;

    private CompletableFuture<BitmapFont> font;
    private CompletableFuture<Void> loadComplete;
    private BitmapText statText;
    private Statistics statistics;

    private String[] statLabels;
    private int[] statData;

    private boolean enabled = true;

    private final StringBuilder stringBuilder = new StringBuilder();

    /**
     * Creates a view, loading its font asynchronously.
     *
     * @param allocator allocates the text buffers
     * @param manager loads the font
     * @param stats statistics to display
     */
    public StatsView(MemoryAllocator allocator, AssetManager manager, Statistics stats) {
        this.allocator = allocator;
        this.assetManager = manager;
        this.stats = stats;
        this.font = assetManager.loadImmutableAsync(new AssetKey<>("Interface/Fonts/Console.j3o"));
    }

    /**
     * Returns the height of the text.
     *
     * @return height
     */
    public float getHeight() {
        return statText.getLineHeight() * statLabels.length;
    }

    @Override
    protected void assigned() {
        node.set(BucketHint.class, "gui");
        node.setCullHint(CullHint.Never);

        statistics = stats;
        statistics.setEnabled(enabled);

        statLabels = statistics.getLabels();
        statData = new int[statLabels.length];

        loadComplete = font.thenAccept(f -> {
            statText = node.getScene().createNode(new BitmapText(f, allocator));
            statText.getNode().setTranslation(0, statText.getLineHeight() * statLabels.length, 0);
            node.attachChild(statText.getNode());
        });
    }

    @Override
    protected void destroyed() {
        loadComplete.join(); // wait until font loading has completed
    }

    @Override
    public void update(float tpf) {
        if (!isEnabled() || !font.isDone()) {
            return;
        }

        statistics.getData(statData);
        stringBuilder.setLength(0);

        // Need to walk through it backwards, as the first label
        // should appear at the bottom, not the top.
        for (int i = statLabels.length - 1; i >= 0; i--) {
            stringBuilder.append(statLabels[i]).append(" = ").append(statData[i]).append('\n');
        }
        statText.setText(stringBuilder);
    }

    /**
     * Enables or disables the view and statistics collection.
     *
     * @param enabled true to enable
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        statistics.setEnabled(enabled);
    }

    /**
     * Tests whether this is enabled.
     *
     * @return true if enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

}
