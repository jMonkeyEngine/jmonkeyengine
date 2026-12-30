/*
 * Copyright (c) 2024 jMonkeyEngine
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
package com.jme3.camera;

import com.jme3.bounding.BoundingBox;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector4i;
import com.jme3.commands.CommandBuffer;
import com.jme3.material.ShadingTechnique;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.LoadStorePolicy;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.scene.Bucket;
import com.jme3.scene.RenderList;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.BucketHint;

import java.util.*;

/**
 * Renders a {@link Scene} from a {@link Camera} into a {@link FrameBuffer}.
 *
 * <p>Nodes are sorted into named {@link Bucket buckets}, such as {@link #OPAQUE_BUCKET} and {@link
 * #TRANSPARENT_BUCKET}, each of which renders its nodes with the scene's shading techniques.
 */
public class ViewPort {

    /**
     * Name of the bucket rendering opaque nodes front to back, which nodes without a
     * {@link BucketHint} are rendered in.
     */
    public static final String OPAQUE_BUCKET = "opaque";
    /**
     * Name of the bucket rendering transparent nodes back to front.
     */
    public static final String TRANSPARENT_BUCKET = "transparent";

    /** Camera rendered from. */
    protected final Camera cam;
    /** Scene rendered. */
    protected Scene scene;
    /** Frame buffer rendered to. */
    protected FrameBuffer out;

    /** Color the frame buffer is cleared to. */
    protected final ColorRGBA backColor = new ColorRGBA(0, 0, 0, 0);
    private boolean enabled = true;
    private final LoadStorePolicy loadStore = new LoadStorePolicy();

    private final ViewPortArea area;
    private final Vector4i scissor = new Vector4i(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
    private final Map<String, Bucket> buckets = new LinkedHashMap<>();
    private final RenderList renderList = new RenderList();

    /**
     * Creates a new viewport.
     *
     * @param cam The camera through which the viewport is rendered. The camera
     *     cannot be swapped to a different one after creating the viewport.
     * @param area area of the output framebuffer that this viewport should render to
     */
    public ViewPort(Camera cam, ViewPortArea area) {
        this(cam, null, area);
    }

    /**
     * Creates a new viewport that renders {@code scene}.
     *
     * @param cam The camera through which the viewport is rendered. The camera
     *     cannot be swapped to a different one after creating the viewport.
     * @param scene scene to render, or null to render nothing
     * @param area area of the output framebuffer that this viewport should render to
     */
    public ViewPort(Camera cam, Scene scene, ViewPortArea area) {
        this.cam = cam;
        this.area = area;
        this.scene = scene;
        buckets.put(OPAQUE_BUCKET, Bucket.OPAQUE);
        buckets.put(TRANSPARENT_BUCKET, Bucket.TRANSPARENT);
    }

    /**
     * Renders the scene with the given shading techniques.
     *
     * @param cmd command buffer to record to
     * @param techniqueTypes types of the techniques to render with, in order of preference
     */
    @SafeVarargs
    public final void render(CommandBuffer cmd, Class<? extends ShadingTechnique>... techniqueTypes) {
        render(cmd, Arrays.asList(techniqueTypes));
    }

    /**
     * Renders the nodes of {@link #getScene() the scene} visible to the camera. Does nothing if
     * no scene is set.
     * <p>
     * Visible nodes are ordered by their world bucket hint, lowest first, and within each hint by
     * the {@link #getBuckets() bucket} registered for it, if any. Each bucket is then rendered in
     * turn: every technique, in the order {@code techniques} iterates them, is handed a
     * {@link RenderList.Section section} of the bucket's nodes that no earlier technique rendered,
     * so a node is rendered by the first technique that takes it, and a bucket is finished before
     * the next one starts.
     * <p>
     * The visible nodes are kept from frame to frame in the order they were rendered in, so the
     * next frame's sort, from a similar view, has little to do.
     *
     * <p>
     * Rendering to the {@link #setOutputFrameBuffer(FrameBuffer) output frame buffer} begins and
     * ends within this call, loading and storing its targets as the
     * {@link #getLoadStorePolicy() load/store policy} says.
     *
     * @param cmd command buffer to record into
     * @param techniqueTypes techniques to render with, rendered in the collection's iterator order
     * @throws IllegalStateException if a scene is set but no output frame buffer is
     */
    public void render(CommandBuffer cmd, Collection<Class<? extends ShadingTechnique>> techniqueTypes) {
        if (scene == null) {
            return;
        }
        if (out == null) {
            throw new IllegalStateException("No output frame buffer to render to.");
        }
        scene.updateStates();
        // color targets cleared on load are cleared to the background color
        for (RenderTarget t : out.getColorTargets()) {
            t.getClearColor().set(backColor);
        }
        out.begin(cmd, loadStore);
        cmd.cmdSetViewPort(area);
        applyScissor(cmd);
        scene.preRender(cmd, this);
        List<ShadingTechnique> techniques = new ArrayList<>(techniqueTypes.size());
        for (Class<? extends ShadingTechnique> type : techniqueTypes) {
            ShadingTechnique tech = scene.getTechnique(type);
            if (tech != null) {
                techniques.add(tech);
            }
        }
        BoundingBox box = new BoundingBox();
        Scene.Group visible = scene.createHierarchalGroup(node -> {
            scene.getWorldBounds(node, box);
            return cam.contains(box) != Camera.FrustumIntersect.Outside;
        });
        visible.removeIf((int node) -> !scene.hasMesh(node));
        // IMPORTANT: removeIf() preserves the previous sorted node order, which could already be close
        // to the order we need, while clear() wipes that order out.
        renderList.removeIf(node -> !scene.nodeExists(node) || !visible.contains(node));
        visible.intStream().forEach(renderList::add);
        RenderList.Section all = renderList.section();
        for (Map.Entry<String, Bucket> e : buckets.entrySet()) {
            e.getValue().render(cmd, this, all.partition(node -> scene.getProperty(
                    BucketHint.class, node, e.getKey()).equals(e.getKey())), techniques);
        }
        out.end(cmd);
    }

    /**
     * Sets the scissor to the part of the {@link #getScissor() scissor rectangle} inside the area,
     * since {@link CommandBuffer#cmdSetViewPort} has set it to the whole area.
     */
    private void applyScissor(CommandBuffer cmd) {
        // longs, since the default scissor extends to Integer.MAX_VALUE
        long areaX = (long)area.getViewX(), areaY = (long)area.getViewY();
        long x0 = Math.max(areaX, scissor.x);
        long y0 = Math.max(areaY, scissor.y);
        long x1 = Math.min(areaX + (long)area.getViewWidth(), (long)scissor.x + scissor.z);
        long y1 = Math.min(areaY + (long)area.getViewHeight(), (long)scissor.y + scissor.w);
        cmd.cmdSetScissor((int)x0, (int)y0, (int)Math.max(0, x1 - x0), (int)Math.max(0, y1 - y0));
    }

    /**
     * Sets the scene rendered by {@link #render(CommandBuffer, Collection)}.
     *
     * @param scene scene to render, or null to render nothing
     */
    public void setScene(Scene scene) {
        if (this.scene != scene) {
            this.scene = scene;
            // the kept render order refers to nodes of the previous scene
            renderList.clear();
        }
    }

    /**
     * Returns the scene.
     *
     * @return scene rendered by {@link #render(CommandBuffer, Collection)}, or null
     */
    public Scene getScene() {
        return scene;
    }

    /**
     * Sets the frame buffer that {@link #render(CommandBuffer, Collection) rendering}
     * draws to. Pipelines are created to match its targets' formats.
     *
     * @param out frame buffer to render to; must be set before rendering
     */
    public void setOutputFrameBuffer(FrameBuffer out) {
        this.out = out;
    }

    /**
     * Returns the frame buffer that {@link #render(CommandBuffer, Collection) rendering}
     * draws to.
     *
     * @return output frame buffer, or null
     * @see #setOutputFrameBuffer(FrameBuffer)
     */
    public FrameBuffer getOutputFrameBuffer() {
        return out;
    }

    /**
     * Gets the buckets this viewport renders, by name, in the order they are rendered. A node is
     * rendered in the bucket named by its {@link BucketHint}; nodes without a hint are rendered
     * in the first bucket. Nodes whose hint names no bucket are not rendered. The map may be
     * modified.
     * <p>
     * Buckets named {@value #OPAQUE_BUCKET} and {@value #TRANSPARENT_BUCKET} are registered
     * when the viewport is created.
     *
     * @return buckets by name
     */
    public Map<String, Bucket> getBuckets() {
        return buckets;
    }

    /**
     * Gets how the output framebuffer's targets are loaded when rendering begins, and stored when
     * it ends. It may be modified, e.g. to load what an earlier pass rendered instead of clearing
     * it.
     *
     * @return load and store operations (default: clear, then store)
     */
    public LoadStorePolicy getLoadStorePolicy() {
        return loadStore;
    }

    /**
     * Gets the area this viewport renders to.
     *
     * @return area
     */
    public ViewPortArea getArea() {
        return area;
    }

    /**
     * Returns the scissor.
     *
     * @return scissor
     */
    public Vector4i getScissor() {
        return scissor;
    }

    /**
     * Sets the scissor rectangle.
     *
     * @param x left edge in pixels
     * @param y top edge in pixels
     * @param w width in pixels
     * @param h height in pixels
     */
    public void setScissor(int x, int y, int w, int h) {
        scissor.set(x, y, w, h);
    }

    /**
     * Disables the scissor test.
     */
    public void disableScissor() {
        scissor.set(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    /**
     * Returns the camera which renders the attached scenes.
     *
     * @return the camera which renders the attached scenes.
     *
     * @see Camera
     */
    public Camera getCamera() {
        return cam;
    }

    /**
     * Sets the background color, which the output frame buffer's color targets are cleared to
     * when the {@link #getLoadStorePolicy() load/store policy} clears them.
     *
     * @param background the background color.
     */
    public void setBackgroundColor(ColorRGBA background) {
        backColor.set(background);
    }

    /**
     * Returns the background color of this ViewPort.
     *
     * @return the background color of this ViewPort
     *
     * @see #setBackgroundColor(com.jme3.math.ColorRGBA)
     */
    public ColorRGBA getBackgroundColor() {
        return backColor;
    }

    /**
     * Enables or disables this ViewPort.
     *
     * @param enable If the viewport should be disabled or enabled.
     */
    public void setEnabled(boolean enable) {
        this.enabled = enable;
    }

    /**
     * Returns true if the viewport is enabled, false otherwise.
     *
     * @return true if the viewport is enabled, false otherwise.
     * @see #setEnabled(boolean)
     */
    public boolean isEnabled() {
        return enabled;
    }

}
