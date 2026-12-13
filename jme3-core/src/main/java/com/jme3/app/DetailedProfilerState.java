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
package com.jme3.app;

import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.InputManager;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPortArea;
import com.jme3.scene.Mesh;
import com.jme3.scene.shape.Quad;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.material.experimental.UnshadedTechnique;
import com.jme3.vulkan.pipeline.graphics.ColorBlendAttachment;
import com.jme3.vulkan.scene.CullHint;
import com.jme3.vulkan.scene.InheritMode;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.BaseColor;
import com.jme3.vulkan.scene.properties.Blend;
import com.jme3.window.App;
import com.jme3.window.AppRunner;
import com.jme3.window.input.KeyInput;
import com.jme3.window.input.MouseInput;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;

/**
 * Displays the sections measured by a {@link DetailedProfiler} as a tree along the right edge
 * of the screen, each with its average CPU time. F6 toggles the display; clicking a section
 * collapses or expands it, and clicking its check box adds it to the selected total.
 * <p>
 * The display is a root node of a scene given to the state, which should be rendered on top of
 * everything else with a camera whose units are pixels, the origin at the bottom left corner,
 * and y pointing up, e.g. a GUI scene. Its nodes are tagged {@link UnshadedTechnique#TAG}, so
 * the scene must render that technique. The state closes a frame of its profiler each time it
 * is updated, so it should be added to the runner before the apps it profiles.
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

    private final DetailedProfiler prof = new DetailedProfiler();
    private final Scene scene;
    private final MemoryAllocator allocator;
    private final BitmapFont font;
    private final BitmapFont bigFont;
    private final ViewPortArea screen;
    private final InputManager inputManager;

    private float time = 0;
    private boolean enabled = true;
    private Node ui;
    private Quad background;
    private float screenWidth = -1;
    private float screenHeight = -1;
    private final Map<String, StatLineView> lines = new HashMap<>();
    private double totalTimeCpu;

    private Label frameTimeValue;
    private Label frameCpuTimeValue;
    private Label hideInsignificantField;

    private Label selectedField;
    private double selectedValueCpu = 0;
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
     * @param scene scene to display the profiler in
     * @param allocator allocates the buffers of the display's meshes
     * @param font font of the section lines, e.g. {@code Interface/Fonts/Console.fnt}
     * @param bigFont font of the headers, e.g. {@code Interface/Fonts/Default.fnt}
     * @param screen area the scene is rendered to, read every update to follow its size
     * @param inputManager input to register the toggle key and clicks with, or null for no input
     */
    public DetailedProfilerState(Scene scene, MemoryAllocator allocator, BitmapFont font, BitmapFont bigFont,
                                 ViewPortArea screen, @Nullable InputManager inputManager) {
        this.scene = scene;
        this.allocator = allocator;
        this.font = font;
        this.bigFont = bigFont;
        this.screen = screen;
        this.inputManager = inputManager;
    }

    @Override
    public void initialize(AppRunner runner) {
        ui = scene.createNode();
        ui.makeRoot();
        // pushed to every text page as well, which are created by the text nodes themselves
        ui.set(Blend.class, new ColorBlendAttachment(ColorBlendAttachment.Mode.Alpha), InheritMode.Push);

        background = new Quad(allocator, PANEL_WIDTH, 1);
        Node darkenStats = scene.createNode();
        darkenStats.setMesh(background);
        darkenStats.setTag(UnshadedTechnique.TAG);
        darkenStats.set(BaseColor.class, new ColorRGBA(0, 0, 0, 0.5f));
        darkenStats.setTranslation(0, 0, -1);
        ui.attachChild(darkenStats);

        rootLine = new StatLineView("Frame");
        rootLine.attach();

        Label frameLabel = new Label(bigFont, "Total Frame Time: ");
        frameLabel.setTranslation(PANEL_WIDTH * 0.5f - bigFont.getLineWidth(frameLabel.getText()), -PADDING);

        Label cpuLabel = new Label(bigFont, "CPU");
        cpuLabel.setTranslation(PANEL_WIDTH * 0.5f - bigFont.getLineWidth(cpuLabel.getText()) / 2, -PADDING - 30);

        frameTimeValue = new Label(bigFont, "");
        frameCpuTimeValue = new Label(bigFont, "");

        selectedField = new Label(font, "Selected: ");
        selectedField.text.setColor(ColorRGBA.Yellow);

        hideInsignificantField = new Label(font, (hideInsignificant ? "X " : "O ") + INSIGNIFICANT);
        hideInsignificantField.setTranslation(PADDING, -PADDING - 75);

        resize();
        setEnabled(enabled);

        if (inputManager != null) {
            inputManager.addMapping(TOGGLE_KEY, new KeyTrigger(KeyInput.KEY_F6));
            inputManager.addMapping(CLICK_KEY, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
            inputManager.addListener(inputListener, TOGGLE_KEY, CLICK_KEY);
        }
    }

    @Override
    public void update(AppRunner runner) {
        prof.closeFrame();
        if (screen.getWidth() != screenWidth || screen.getHeight() != screenHeight) {
            resize();
        }
        time += runner.getTimer().getTimePerFrame();
        if (time > REFRESH_TIME) {
            if (enabled) {
                displayData(prof.getStats());
            }
            time = 0;
        }
    }

    @Override
    public void requestClose(AppRunner runner) {}

    @Override
    public void destroy(AppRunner runner) {
        if (inputManager != null) {
            inputManager.deleteMapping(TOGGLE_KEY);
            inputManager.deleteMapping(CLICK_KEY);
            inputManager.removeListener(inputListener);
        }
        // destroys the text nodes' pages along with their buffers
        scene.destroyTree(ui.getId());
        destroyBuffers(background);
        lines.clear();
        ui = null;
        background = null;
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {}

    /**
     * Places the panel along the right edge of the screen, as tall as the screen.
     */
    private void resize() {
        screenWidth = screen.getWidth();
        screenHeight = screen.getHeight();
        ui.setTranslation(screenWidth - PANEL_WIDTH, screenHeight, 0);
        // the background hangs down from the top of the panel
        background.updateGeometry(PANEL_WIDTH, -Math.max(screenHeight, 1));
    }

    private void displayData(Map<String, DetailedProfiler.StatLine> data) {
        for (StatLineView statLine : lines.values()) {
            statLine.reset();
            statLine.detach();
        }
        rootLine.reset();
        for (Map.Entry<String, DetailedProfiler.StatLine> e : data.entrySet()) {
            StatLineView line = getStatLineView(e.getKey());
            line.setMeasured(e.getValue().getAverageCpu());
            line.attach();
            // parents are measured themselves, but may not have been yet, e.g. while still open
            for (String parent = getParent(e.getKey()); parent != null; parent = getParent(parent)) {
                StatLineView parentView = getStatLineView(parent);
                parentView.children.add(line);
                parentView.attach();
                line = parentView;
            }
            rootLine.children.add(line);
        }
        // the frame's sections are its top level sections, so it is their sum
        rootLine.measured = false;
        totalTimeCpu = rootLine.getValue();
        layout();
    }

    private void layout() {
        height = 0;
        selectedValueCpu = 0;
        rootLine.layout(0);

        frameTimeValue.setText(df.format(getMsFromNs(prof.getAverageFrameTime())) + "ms");
        frameTimeValue.setTranslation(PANEL_WIDTH / 2, -PADDING);
        setColor(frameTimeValue.text, prof.getAverageFrameTime(), totalTimeCpu, false, false);

        frameCpuTimeValue.setText(df.format(getMsFromNs(totalTimeCpu)) + "ms");
        frameCpuTimeValue.setTranslation(
                PANEL_WIDTH / 2 - bigFont.getLineWidth(frameCpuTimeValue.getText()) / 2, -PADDING - 50);
        setColor(frameCpuTimeValue.text, totalTimeCpu, totalTimeCpu, false, false);

        selectedField.setText("Selected: " + df.format(getMsFromNs(selectedValueCpu)) + "ms");
        selectedField.setTranslation(
                3 * PANEL_WIDTH / 4 - font.getLineWidth(selectedField.getText()) / 2, -PADDING - 75);
    }

    private StatLineView getStatLineView(String path) {
        return lines.computeIfAbsent(path, p -> new StatLineView(getLeaf(p)));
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
     * @return the profiler whose sections are displayed
     */
    public DetailedProfiler getProfiler() {
        return prof;
    }

    /**
     * @return root node of the display, or null if the state is not initialized
     */
    public Node getUiNode() {
        return ui;
    }

    /**
     * Shows or hides the display. The profiler keeps measuring while it is hidden.
     *
     * @param enabled true to show the display
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (ui != null) {
            ui.setCullHint(enabled ? CullHint.Inherit : CullHint.Always);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    private double getMsFromNs(double time) {
        return time / 1000000.0;
    }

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

        Vector3f lp = hideInsignificantField.node.getWorldTranslation();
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

    private static void destroyBuffers(Mesh mesh) {
        for (StructArray<? extends Struct> vb : mesh.getVertexBuffers()) {
            if (vb instanceof StructList) {
                ((StructList<?>)vb).getBuffer().destroy();
            }
        }
        if (mesh.getIndexBuffer() != null) {
            mesh.getIndexBuffer().getBuffer().destroy();
        }
    }

    /**
     * A text node of the display.
     */
    private class Label {

        final Node node;
        final BitmapText text;

        Label(BitmapFont font, String content) {
            text = new BitmapText(font, allocator);
            text.setText(content);
            node = scene.createNode();
            node.setType(text);
            // the text's pages are what render it
            for (int page : node.children()) {
                scene.setTag(UnshadedTechnique.TAG, page);
            }
            ui.attachChild(node);
        }

        void setText(String content) {
            text.setText(content);
        }

        String getText() {
            return text.getText();
        }

        void setTranslation(float x, float y) {
            node.setTranslation(x, y, 0);
        }

        void setVisible(boolean visible) {
            node.setCullHint(visible ? CullHint.Inherit : CullHint.Always);
        }

    }

    private class StatLineView {
        final Label label;
        final Label cpuText;
        final Label checkBox;
        double cpuValue;
        boolean measured;
        private boolean expended = true;
        private boolean visible = true;
        private boolean selected = false;
        private boolean attached = true;
        final String text;

        final Set<StatLineView> children = new LinkedHashSet<>();

        public StatLineView(String label) {
            this.text = label;
            this.label = new Label(font, "- " + label);
            this.checkBox = new Label(font, "O");
            this.cpuText = new Label(font, "");
        }

        public void onClick(Vector2f pos) {

            if (!visible || !attached) {
                return;
            }

            Vector3f lp = label.node.getWorldTranslation();
            Vector3f cp = checkBox.node.getWorldTranslation();
            if (pos.x > cp.x
                    && pos.y < lp.y && pos.y > lp.y - LINE_HEIGHT) {

                float width = font.getLineWidth(checkBox.getText());
                if (pos.x >= cp.x && pos.x <= (cp.x + width)) {
                    selected = !selected;
                    checkBox.setText(selected ? "X" : "O");
                } else {
                    setExpended(!expended);
                }
            }
        }

        public void setExpended(boolean expended) {
            this.expended = expended;
            label.setText((expended ? "- " : "+ ") + text);
            for (StatLineView child : children) {
                child.setVisible(expended);
            }
        }

        /**
         * @return measured time, or the sum of the children's if this section was not measured
         */
        public double getValue() {
            if (measured) {
                return cpuValue;
            }
            double sum = 0;
            for (StatLineView child : children) {
                sum += child.getValue();
            }
            return sum;
        }

        public void layout(int indent) {

            double value = getValue();
            cpuText.setText(df.format(getMsFromNs(value)) + "ms");
            boolean insignificant = setColor(cpuText.text, value, totalTimeCpu, !children.isEmpty(), expended);

            if (insignificant && hideInsignificant) {
                setVisible(false);
            }

            if (!visible) {
                return;
            }

            if (selected) {
                label.text.setColor(ColorRGBA.Yellow);
                selectedValueCpu += value;
            } else {
                label.text.setColor(ColorRGBA.White);
            }

            int y = -(height * LINE_HEIGHT + HEADER_HEIGHT);

            label.setTranslation(PADDING + indent * PADDING, y);
            cpuText.setTranslation(PANEL_WIDTH - PADDING - font.getLineWidth(cpuText.getText()), y);
            checkBox.setTranslation(3, y);
            height++;
            for (StatLineView child : children) {
                child.layout(indent + 1);
            }
        }

        public void setMeasured(double cpu) {
            cpuValue = cpu;
            measured = true;
        }

        public void attach() {
            if (!attached) {
                ui.attachChild(label.node);
                ui.attachChild(cpuText.node);
                ui.attachChild(checkBox.node);
                attached = true;
            }
        }

        public void detach() {
            if (attached) {
                label.node.detach();
                cpuText.node.detach();
                checkBox.node.detach();
                attached = false;
            }
        }

        public void reset() {
            children.clear();
            cpuValue = 0;
            measured = false;
        }

        public void setVisible(boolean visible) {
            this.visible = visible;
            label.setVisible(visible);
            cpuText.setVisible(visible);
            checkBox.setVisible(visible);

            for (StatLineView child : children) {
                child.setVisible(visible && expended);
            }
        }

        @Override
        public String toString() {
            return label.getText() + " - " + df.format(getMsFromNs(getValue())) + "ms";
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
