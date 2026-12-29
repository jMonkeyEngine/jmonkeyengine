/*
 * Copyright (c) 2017-2021 jMonkeyEngine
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
import com.jme3.input.InputManager;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.camera.ViewPortArea;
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
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;

/**
 * Displays the timings recorded by a {@link DetailedProfiler} as a panel on the right
 * of the screen, refreshed once a second.
 *
 * <p>The panel is a root node of a scene given to the state, which should be rendered
 * on top of everything else with a camera whose units are pixels, the origin at the
 * bottom left corner, and y pointing up, e.g. a GUI scene. The panel's background is
 * tagged {@link UnshadedTechnique#TAG}, so the scene must render that technique. How
 * the text is drawn is up to the scene, as for any {@link BitmapText}.</p>
 *
 * <p>The state does not install its {@link #getProfiler() profiler}: whatever is
 * profiled must report its steps to it. Only CPU timings are recorded. The state ends the
 * profiler's frame when it refreshes the panel.</p>
 *
 * Created by Nehon on 25/01/2017.
 */
public class DetailedProfilerState implements App {

    private static final int PANEL_WIDTH = 400;
    private static final int PADDING = 10;
    private static final int LINE_HEIGHT = 12;
    private static final int HEADER_HEIGHT = 100;
    private static final float REFRESH_TIME = 1.0f;
    private static final String TOGGLE_KEY = "Toggle_Detailed_Profiler";
    private static final String CLICK_KEY = "Click_Detailed_Profiler";
    private static final String INSIGNIFICANT = "Hide insignificant stat";

    private final Scene guiScene;
    private final MemoryAllocator allocator;
    private final AssetManager assetManager;
    private final ViewPortArea screen;
    private final InputManager inputManager;
    private final DetailedProfiler prof = new DetailedProfiler();
    private boolean enabled;

    private float time = 0;
    private BitmapFont font;
    private BitmapFont bigFont;
    private Node ui;
    private Quad darkenMesh;
    private final Map<String, StatLineView> lines = new HashMap<>();
    private double totalTimeCpu;
    private double totalTimeGpu;
    private int maxLevel = 0;

    private BitmapText frameTimeValue;
    private BitmapText frameCpuTimeValue;
    private BitmapText frameGpuTimeValue;
    private BitmapText hideInsignificantField;

    private BitmapText selectedField;
    private double selectedValueCpu = 0;
    private double selectedValueGpu = 0;
    private boolean hideInsignificant = false;

    private StatLineView rootLine;
    private int height = 0;
    private final DecimalFormat df = new DecimalFormat("##0.00", new DecimalFormatSymbols(Locale.US));

    private final ColorRGBA dimmedWhite = ColorRGBA.White.mult(0.7f);
    private final ColorRGBA dimmedGreen = ColorRGBA.Green.mult(0.7f);
    private final ColorRGBA dimmedOrange = ColorRGBA.Orange.mult(0.7f);
    private final ColorRGBA dimmedRed = ColorRGBA.Red.mult(0.7f);

    private final ProfilerInputListener inputListener = new ProfilerInputListener();

    /**
     * Creates the state, initially enabled.
     *
     * @param guiScene scene to display the panel in
     * @param allocator allocates the buffers of the panel's meshes
     * @param assetManager loads the fonts
     * @param screen area the scene is rendered to; the panel is placed at its top right
     * @param inputManager input to register the toggle key and clicks with, or null for no input
     */
    public DetailedProfilerState(Scene guiScene, MemoryAllocator allocator, AssetManager assetManager,
                                 ViewPortArea screen, @Nullable InputManager inputManager) {
        this(guiScene, allocator, assetManager, screen, inputManager, true);
    }

    /**
     * Creates the state.
     *
     * @param guiScene scene to display the panel in
     * @param allocator allocates the buffers of the panel's meshes
     * @param assetManager loads the fonts
     * @param screen area the scene is rendered to; the panel is placed at its top right
     * @param inputManager input to register the toggle key and clicks with, or null for no input
     * @param enabled true to show the panel initially
     */
    public DetailedProfilerState(Scene guiScene, MemoryAllocator allocator, AssetManager assetManager,
                                 ViewPortArea screen, @Nullable InputManager inputManager, boolean enabled) {
        this.guiScene = guiScene;
        this.allocator = allocator;
        this.assetManager = assetManager;
        this.screen = screen;
        this.inputManager = inputManager;
        this.enabled = enabled;
    }

    @Override
    public void initialize(AppRunner runner) {
        float screenHeight = screen.getHeight();
        ui = guiScene.createNode();
        ui.makeRoot();
        ui.setTranslation(screen.getWidth() - PANEL_WIDTH, screenHeight, 0);

        darkenMesh = new Quad(allocator, PANEL_WIDTH, screenHeight);
        Node darkenStats = guiScene.createNode();
        darkenStats.setMesh(darkenMesh);
        darkenStats.setTag(UnshadedTechnique.TAG);
        darkenStats.set(BaseColor.class, new ColorRGBA(0, 0, 0, 0.5f));
        darkenStats.set(Blend.class, new ColorBlendAttachment(ColorBlendAttachment.Mode.Alpha));
        darkenStats.setTranslation(0, -screenHeight, -1);
        ui.attachChild(darkenStats);

        font = assetManager.loadImmutable(new AssetKey<BitmapFont>("Interface/Fonts/Console.j3o"));
        bigFont = assetManager.loadImmutable(new AssetKey<BitmapFont>("Interface/Fonts/Default.j3o"));
        rootLine = new StatLineView("Frame");
        rootLine.attachTo(ui);

        BitmapText frameLabel = createText(bigFont);
        frameLabel.setText("Total Frame Time: ");
        ui.attachChild(frameLabel.getNode());
        frameLabel.getNode().setTranslation(
                new Vector3f(PANEL_WIDTH / 2 - bigFont.getLineWidth(frameLabel.getText()), -PADDING, 0));

        BitmapText cpuLabel = createText(bigFont);
        cpuLabel.setText("CPU");
        ui.attachChild(cpuLabel.getNode());
        cpuLabel.getNode().setTranslation(PANEL_WIDTH / 4 - bigFont.getLineWidth(cpuLabel.getText()) / 2,
                -PADDING - 30, 0);

        BitmapText gpuLabel = createText(bigFont);
        gpuLabel.setText("GPU");
        ui.attachChild(gpuLabel.getNode());
        gpuLabel.getNode().setTranslation(3 * PANEL_WIDTH / 4 - bigFont.getLineWidth(gpuLabel.getText()) / 2,
                -PADDING - 30, 0);

        frameTimeValue = createText(bigFont);
        frameCpuTimeValue = createText(bigFont);
        frameGpuTimeValue = createText(bigFont);

        selectedField = createText(font);
        selectedField.setText("Selected: ");
        selectedField.getNode().setTranslation(PANEL_WIDTH / 2, -PADDING - 75, 0);
        selectedField.setColor(ColorRGBA.Yellow);

        ui.attachChild(frameTimeValue.getNode());
        ui.attachChild(frameCpuTimeValue.getNode());
        ui.attachChild(frameGpuTimeValue.getNode());
        ui.attachChild(selectedField.getNode());

        hideInsignificantField = createText(font);
        hideInsignificantField.setText("O " + INSIGNIFICANT);
        hideInsignificantField.getNode().setTranslation(PADDING, -PADDING - 75, 0);
        ui.attachChild(hideInsignificantField.getNode());

        if (inputManager != null) {
            inputManager.addMapping(TOGGLE_KEY, new KeyTrigger(KeyInput.KEY_F6));
            inputManager.addMapping(CLICK_KEY, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
            inputManager.addListener(inputListener, TOGGLE_KEY, CLICK_KEY);
        }

        setEnabled(enabled);
    }

    private BitmapText createText(BitmapFont font) {
        return guiScene.createNode(new BitmapText(font, allocator));
    }

    @Override
    public void update(AppRunner runner) {
        if (!enabled) {
            return;
        }
        time += runner.getTimer().getTimePerFrame();
        if (time > REFRESH_TIME) {
            prof.appStep(AppStep.EndFrame);
            Map<String, DetailedProfiler.StatLine> data = prof.getStats();
            displayData(data);
            time = 0;
        }
    }

    @Override
    public void requestClose(AppRunner runner) {}

    @Override
    public void destroy(AppRunner runner) {
        if (inputManager != null) {
            if (inputManager.hasMapping(TOGGLE_KEY)) {
                inputManager.deleteMapping(TOGGLE_KEY);
            }
            if (inputManager.hasMapping(CLICK_KEY)) {
                inputManager.deleteMapping(CLICK_KEY);
            }
            inputManager.removeListener(inputListener);
        }
        // lines may be detached from the panel, so they are destroyed separately
        for (StatLineView line : lines.values()) {
            line.destroy();
        }
        rootLine.destroy();
        guiScene.destroyTree(ui.getId());
        darkenMesh.getVertexBuffers().forEach(b -> b.getBuffer().destroy());
        darkenMesh.getIndexBuffer().getBuffer().destroy();
        lines.clear();
        ui = null;
        darkenMesh = null;
        rootLine = null;
        frameTimeValue = frameCpuTimeValue = frameGpuTimeValue = null;
        selectedField = hideInsignificantField = null;
        time = 0;
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {}

    private void displayData(Map<String, DetailedProfiler.StatLine> data) {
        if (data == null || data.isEmpty()) {
            return;
        }

        for (StatLineView statLine : lines.values()) {
            statLine.reset();
            statLine.removeFromParent();
        }
        rootLine.reset();
        maxLevel = 0;
        for (String path : data.keySet()) {
            if (path.equals("EndFrame")) {
                continue;
            }
            maxLevel = Math.max(maxLevel, path.split("/").length);
            StatLineView line = getStatLineView(path);
            DetailedProfiler.StatLine statLine = data.get(path);
            line.updateValues(statLine.getAverageCpu(), statLine.getAverageGpu());
            String parent = getParent(path);
            while (parent != null) {
                StatLineView parentView = getStatLineView(parent);
                parentView.updateValues(statLine.getAverageCpu(), statLine.getAverageGpu());
                parentView.children.add(line);
                line.attachTo(ui);
                line = parentView;
                parent = getParent(parent);
            }
            rootLine.children.add(line);
            line.attachTo(ui);
            rootLine.updateValues(statLine.getAverageCpu(), statLine.getAverageGpu());
        }

        totalTimeCpu = rootLine.cpuValue;
        totalTimeGpu = rootLine.gpuValue + data.get("EndFrame").getAverageGpu();

        layout();

    }

    private void layout() {
        height = 0;
        selectedValueCpu = 0;
        selectedValueGpu = 0;
        rootLine.layout(0);

        frameTimeValue.setText(df.format(getMsFromNs(prof.getAverageFrameTime())) + "ms");
        frameTimeValue.getNode().setTranslation(PANEL_WIDTH / 2, -PADDING, 0);
        setColor(frameTimeValue, prof.getAverageFrameTime(), totalTimeCpu, false, false);

        frameCpuTimeValue.setText(df.format(getMsFromNs(totalTimeCpu)) + "ms");
        frameCpuTimeValue.getNode().setTranslation(
                new Vector3f(PANEL_WIDTH / 4 - bigFont.getLineWidth(frameCpuTimeValue.getText()) / 2,
                -PADDING - 50, 0));
        setColor(frameCpuTimeValue, totalTimeCpu, totalTimeCpu, false, false);

        frameGpuTimeValue.setText(df.format(getMsFromNs(totalTimeGpu)) + "ms");
        frameGpuTimeValue.getNode().setTranslation(
                new Vector3f(3 * PANEL_WIDTH / 4 - bigFont.getLineWidth(frameGpuTimeValue.getText()) / 2,
                -PADDING - 50, 0));
        setColor(frameGpuTimeValue, totalTimeGpu, totalTimeGpu, false, false);

        selectedField.setText("Selected: " + df.format(getMsFromNs(selectedValueCpu)) + "ms / "
                + df.format(getMsFromNs(selectedValueGpu)) + "ms");

        selectedField.getNode().setTranslation(
                3 * PANEL_WIDTH / 4 - font.getLineWidth(selectedField.getText()) / 2, -PADDING - 75, 0);
    }

    private StatLineView getStatLineView(String path) {
        StatLineView line = lines.get(path);

        if (line == null) {
            line = new StatLineView(getLeaf(path));
            lines.put(path, line);
            line.attachTo(ui);
        }
        return line;
    }

    private String getLeaf(String path) {
        int idx = path.lastIndexOf("/");
        return idx >= 0 ? path.substring(idx + 1) : path;
    }

    private String getParent(String path) {
        int idx = path.lastIndexOf("/");
        return idx >= 0 ? path.substring(0, idx) : null;
    }

    /**
     * Returns the profiler.
     *
     * @return the profiler whose timings are displayed
     */
    public DetailedProfiler getProfiler() {
        return prof;
    }

    /**
     * Returns the node holding the panel.
     *
     * @return the panel's root node, or null if the state is not initialized
     */
    public Node getUiNode() {
        return ui;
    }

    private double getMsFromNs(double time) {
        return time / 1000000.0;
    }

    /**
     * Shows or hides the panel. The panel is not refreshed while hidden.
     *
     * @param enabled true to show the panel
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (ui != null) {
            ui.setCullHint(enabled ? CullHint.Inherit : CullHint.Always);
        }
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
     * Colors a time by how significant it is.
     *
     * @param t text to color
     * @param value time in nanoseconds
     * @param totalTime total frame time in nanoseconds
     * @param isParent true if the step has children
     * @param expended true if the step is expanded
     * @return true if the time is insignificant
     */
    public boolean setColor(BitmapText t, double value, double totalTime, boolean isParent,
            boolean expended) {

        boolean dimmed = isParent && expended;
        boolean insignificant = false;

        if (value > 1000000000.0 / 30.0) {
            t.setColor(dimmed ? dimmedRed : ColorRGBA.Red);
        } else if (value > 1000000000.0 / 60.0) {
            t.setColor(dimmed ? dimmedOrange : ColorRGBA.Orange);
        } else if (value > totalTime / 3) {
            t.setColor(dimmed ? dimmedGreen : ColorRGBA.Green);
        } else if (value < 30000) {
            t.setColor(ColorRGBA.DarkGray);
            insignificant = true;
        } else {
            t.setColor(dimmed ? dimmedWhite : ColorRGBA.White);
        }
        return insignificant;
    }

    private void handleClick(Vector2f pos) {

        Vector3f lp = hideInsignificantField.getNode().getWorldTranslation();
        float width = font.getLineWidth(hideInsignificantField.getText());
        if (pos.x > lp.x && pos.x < (lp.x + width)
                && pos.y < lp.y && pos.y > lp.y - LINE_HEIGHT) {
            hideInsignificant = !hideInsignificant;
            hideInsignificantField.setText((hideInsignificant ? "X " : "O ") + INSIGNIFICANT);
            if (!hideInsignificant) {
                rootLine.setExpended(true);
            }
        }

        rootLine.onClick(pos);
        for (StatLineView statLineView : lines.values()) {
            statLineView.onClick(pos);
        }
        layout();
    }

    private class StatLineView {
        BitmapText label;
        BitmapText cpuText;
        BitmapText gpuText;
        BitmapText checkBox;
        double cpuValue;
        double gpuValue;
        private boolean expended = true;
        private boolean visible = true;
        private boolean selected = false;
        String text;

        Set<StatLineView> children = new LinkedHashSet<>();

        public StatLineView(String label) {
            this.text = label;
            this.label = createText(font);
            this.checkBox = createText(font);
            this.checkBox.setText("O");
            this.label.setText("- " + label);
            this.cpuText = createText(font);
            this.gpuText = createText(font);
        }

        public void onClick(Vector2f pos) {

            if (!visible) {
                return;
            }

            Vector3f lp = label.getNode().getWorldTranslation();
            Vector3f cp = checkBox.getNode().getWorldTranslation();
            if (pos.x > cp.x
                    && pos.y < lp.y && pos.y > lp.y - LINE_HEIGHT) {

                float width = font.getLineWidth(checkBox.getText());
                if (pos.x >= cp.x && pos.x <= (cp.x + width)) {
                    selected = !selected;
                    if (selected) {
                        checkBox.setText("X");
                    } else {
                        checkBox.setText("O");
                    }
                } else {
                    setExpended(!expended);
                }
            }
        }

        public void setExpended(boolean expended) {
            this.expended = expended;
            if (expended) {
                label.setText("- " + text);
            } else {
                label.setText("+ " + text);
            }
            for (StatLineView child : children) {
                child.setVisible(expended);
            }
        }

        public void layout(int indent) {

            boolean insignificant;
            cpuText.setText(df.format(getMsFromNs(cpuValue)) + "ms /");
            insignificant = setColor(cpuText, cpuValue, totalTimeCpu, !children.isEmpty(), expended);
            gpuText.setText(" " + df.format(getMsFromNs(gpuValue)) + "ms");
            insignificant &= setColor(gpuText, gpuValue, totalTimeGpu, !children.isEmpty(), expended);

            if (insignificant && hideInsignificant) {
                setVisible(false);
            }

            if (!visible) {
                return;
            }

            if (selected) {
                label.setColor(ColorRGBA.Yellow);
                selectedValueCpu += cpuValue;
                selectedValueGpu += gpuValue;
            } else {
                label.setColor(ColorRGBA.White);
            }

            int y = -(height * LINE_HEIGHT + HEADER_HEIGHT);

            label.getNode().setTranslation(PADDING + indent * PADDING, y, 0);
            float gpuPos = PANEL_WIDTH - font.getLineWidth(gpuText.getText())
                    - PADDING * (maxLevel - indent + 1);
            cpuText.getNode().setTranslation(gpuPos - font.getLineWidth(cpuText.getText()), y, 0);
            gpuText.getNode().setTranslation(gpuPos, y, 0);

            checkBox.getNode().setTranslation(3, y, 0);
            height++;
            for (StatLineView child : children) {
                child.layout(indent + 1);
            }
        }

        public void updateValues(double cpu, double gpu) {
            cpuValue += cpu;
            gpuValue += gpu;
        }

        public void attachTo(Node node) {
            node.attachChild(label.getNode());
            node.attachChild(cpuText.getNode());
            node.attachChild(gpuText.getNode());
            node.attachChild(checkBox.getNode());
        }

        public void removeFromParent() {
            label.getNode().detach();
            cpuText.getNode().detach();
            gpuText.getNode().detach();
            checkBox.getNode().detach();
        }

        public void destroy() {
            guiScene.destroyTree(label.getNode().getId());
            guiScene.destroyTree(cpuText.getNode().getId());
            guiScene.destroyTree(gpuText.getNode().getId());
            guiScene.destroyTree(checkBox.getNode().getId());
        }

        public void reset() {
            children.clear();
            cpuValue = 0;
            gpuValue = 0;
        }

        public void setVisible(boolean visible) {
            this.visible = visible;
            CullHint hint = visible ? CullHint.Inherit : CullHint.Always;
            label.getNode().setCullHint(hint);
            cpuText.getNode().setCullHint(hint);
            gpuText.getNode().setCullHint(hint);
            checkBox.getNode().setCullHint(hint);

            for (StatLineView child : children) {
                child.setVisible(visible && expended);
            }

        }

        @Override
        public String toString() {
            return label.getText() + " - " + df.format(getMsFromNs(cpuValue)) + "ms / "
                    + df.format(getMsFromNs(gpuValue)) + "ms";
        }
    }

    private class ProfilerInputListener implements ActionListener {
        @Override
        public void onAction(String name, boolean isPressed, float tpf) {
            if (name.equals(TOGGLE_KEY) && isPressed) {
                setEnabled(!isEnabled());
            }
            if (isEnabled() && name.equals(CLICK_KEY) && isPressed) {
                handleClick(inputManager.getCursorPosition());
            }
        }
    }
}
