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
package com.jme3.renderer;

import com.jme3.bounding.BoundingBox;
import com.jme3.math.ColorRGBA;
import com.jme3.post.SceneProcessor;
import com.jme3.renderer.pipeline.RenderPipeline;
import com.jme3.util.SafeArrayList;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.material.experimental.ShadingTechnique;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.LoadStorePolicy;
import com.jme3.vulkan.render.Bucket;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;

import java.util.*;

/**
 * Represents a view inside the display window or an {@link #setOutputFrameBuffer(FrameBuffer)
 * output framebuffer} to which a {@link Scene} is rendered.
 *
 * <p>A viewport has a camera, fixed at construction, through which its
 * {@link #setScene(Scene) scene} is viewed, and an {@link #getArea() area} of the output it
 * renders to. By default, a viewport does not clear the framebuffer, but it can be set to
 * {@link #setClearFlags(boolean, boolean, boolean) clear the framebuffer}. The background color
 * which the color buffer is cleared to can be specified via the
 * {@link #setBackgroundColor(com.jme3.math.ColorRGBA)} method.
 *
 * <p>{@link #render(CommandBuffer, Collection) Rendering} culls the scene's nodes against the
 * camera and groups the visible nodes by their world bucket hint, ordering each group with the
 * {@link #getBuckets() bucket} registered for its hint. Groups are rendered one after another,
 * each passed through a sequence of {@link ShadingTechnique shading techniques} in order; a
 * technique takes the nodes it renders, so every node is rendered by the first technique that
 * accepts it. The visible nodes are kept in a {@link RenderList} between frames, so their order
 * from one frame is a close starting point for the next.
 *
 * <p>A ViewPort has a list of {@link SceneProcessor}s which can
 * control how the ViewPort is rendered by the {@link RenderManager}.
 *
 * @author Kirill Vainer
 *
 * @see RenderManager
 * @see SceneProcessor
 * @see Scene
 * @see ShadingTechnique
 * @see Camera
 */
public class ViewPort {

    protected final Camera cam;
    protected final SafeArrayList<SceneProcessor> processors = new SafeArrayList<>(SceneProcessor.class);
    protected Scene scene;
    protected RenderPipeline pipeline;
    protected FrameBuffer out = null;

    protected final ColorRGBA backColor = new ColorRGBA(0, 0, 0, 0);
    @Deprecated protected boolean clearDepth = false;
    @Deprecated protected boolean clearColor = false;
    @Deprecated protected boolean clearStencil = false;
    private boolean enabled = true;
    private final LoadStorePolicy loadStore = new LoadStorePolicy();

    private final ViewPortArea area;
    private final Map<Integer, Bucket> buckets = new HashMap<>();
    private final RenderList renderList = new RenderList();

    /**
     * Creates a new viewport.
     *
     * @param cam The camera through which the viewport is rendered. The camera
     *     cannot be swapped to a different one after creating the viewport.
     * @param area area of the output framebuffer that this viewport should render to
     */
    public ViewPort(Camera cam, ViewPortArea area) {
        this.cam = cam;
        this.area = area;
    }

    @SafeVarargs
    public final void render(CommandBuffer cmd, Class<? extends ShadingTechnique>... techniqueTypes) {
        render(cmd, Arrays.asList(techniqueTypes));
    }

    /**
     * Renders the nodes of {@link #getScene() the scene} visible to the camera.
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
     * @param cmd command buffer to record into
     * @param techniqueTypes techniques to render with, rendered in the collection's iterator order
     */
    public void render(CommandBuffer cmd, Collection<Class<? extends ShadingTechnique>> techniqueTypes) {
        if (scene == null) {
            return;
        }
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
        // IMPORTANT: removeIf() preserves the previous sorted node order, which could already be close
        // to the order we need, while clear() wipes that order out.
        renderList.removeIf(node -> !visible.contains(node));
        visible.intStream().forEach(renderList::add);
        renderList.sort(0, renderList.size(), this::compareNodes);
        int end = renderList.size();
        for (int bucketStart = 0; bucketStart < end;) {
            int hint = scene.getWorldBucketHint(renderList.get(bucketStart));
            int bucketEnd = bucketStart + 1;
            while (bucketEnd < end && scene.getWorldBucketHint(renderList.get(bucketEnd)) == hint) {
                bucketEnd++;
            }
            // each technique takes the nodes it renders out of the section, leaving the rest for the next
            RenderList.Section section = renderList.open(bucketStart, bucketEnd);
            for (ShadingTechnique t : techniques) {
                if (section.isEmpty()) {
                    break;
                }
                t.render(cmd, this, section);
            }
            bucketStart = bucketEnd;
        }
    }

    /**
     * Orders nodes by world bucket hint, then by the bucket registered for that hint.
     */
    private int compareNodes(int a, int b) {
        int hint = scene.getWorldBucketHint(a);
        int c = Integer.compare(hint, scene.getWorldBucketHint(b));
        if (c != 0) {
            return c;
        }
        Bucket bucket = buckets.get(hint);
        return bucket != null ? bucket.compare(this, a, b) : 0;
    }

    /**
     * Sets the scene rendered by {@link #render(CommandBuffer, Collection)}.
     *
     * @param scene scene to render, or null to render nothing
     */
    public void setScene(Scene scene) {
        if (this.scene != scene) {
            this.scene = scene;
            renderList.clear();
        }
    }

    /**
     * @return scene rendered by {@link #render(CommandBuffer, Collection)}, or null
     */
    public Scene getScene() {
        return scene;
    }

    public Map<Integer, Bucket> getBuckets() {
        return buckets;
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
     * Gets the list of {@link SceneProcessor scene processors} that were
     * added to this <code>ViewPort</code>.
     *
     * @return the list of processors attached to this ViewPort
     *
     * @see #addProcessor(com.jme3.post.SceneProcessor)
     */
    public SafeArrayList<SceneProcessor> getProcessors() {
        return processors;
    }

    /**
     * Adds a {@link SceneProcessor} to this ViewPort.
     *
     * <p>SceneProcessors that are added to the ViewPort will be notified
     * of events as the ViewPort is being rendered by the {@link RenderManager}.
     *
     * @param processor The processor to add
     *
     * @see SceneProcessor
     */
    public void addProcessor(SceneProcessor processor) {
        if (processor == null) {
            throw new IllegalArgumentException("Processor cannot be null.");
        }
        processors.add(processor);
    }

    /**
     * Removes a {@link SceneProcessor} from this ViewPort.
     *
     * <p>The processor will no longer receive events occurring to this ViewPort.
     *
     * @param processor The processor to remove
     *
     * @see SceneProcessor
     */
    public void removeProcessor(SceneProcessor processor) {
        if (processor == null) {
            throw new IllegalArgumentException("Processor cannot be null.");
        }
        processors.remove(processor);
        processor.cleanup();
    }

    /**
     * Removes all {@link SceneProcessor scene processors} from this
     * ViewPort.
     *
     * @see SceneProcessor
     */
    public void clearProcessors() {
        for (SceneProcessor proc : processors) {
            proc.cleanup();
        }
        processors.clear();
    }

    /**
     * Checks if depth buffer clearing is enabled.
     *
     * @return true if depth buffer clearing is enabled.
     *
     * @see #setClearDepth(boolean)
     */
    public boolean isClearDepth() {
        return clearDepth;
    }

    /**
     * Enables or disables clearing of the depth buffer for this ViewPort.
     *
     * <p>By default depth clearing is disabled.
     *
     * @param clearDepth Enable/disable depth buffer clearing.
     */
    public void setClearDepth(boolean clearDepth) {
        this.clearDepth = clearDepth;
    }

    /**
     * Checks if color buffer clearing is enabled.
     *
     * @return true if color buffer clearing is enabled.
     *
     * @see #setClearColor(boolean)
     */
    public boolean isClearColor() {
        return clearColor;
    }

    /**
     * Enables or disables clearing of the color buffer for this ViewPort.
     *
     * <p>By default color clearing is disabled.
     *
     * @param clearColor Enable/disable color buffer clearing.
     */
    public void setClearColor(boolean clearColor) {
        this.clearColor = clearColor;
    }

    /**
     * Checks if stencil buffer clearing is enabled.
     *
     * @return true if stencil buffer clearing is enabled.
     *
     * @see #setClearStencil(boolean)
     */
    public boolean isClearStencil() {
        return clearStencil;
    }

    /**
     * Enables or disables clearing of the stencil buffer for this ViewPort.
     *
     * <p>Stencil clearing is disabled by default.</p>
     *
     * @param clearStencil Enable/disable stencil buffer clearing.
     */
    public void setClearStencil(boolean clearStencil) {
        this.clearStencil = clearStencil;
    }

    /**
     * Sets the clear flags (color, depth, stencil) in one call.
     *
     * @param color If color buffer clearing should be enabled.
     * @param depth If depth buffer clearing should be enabled.
     * @param stencil If stencil buffer clearing should be enabled.
     *
     * @see #setClearColor(boolean)
     * @see #setClearDepth(boolean)
     * @see #setClearStencil(boolean)
     */
    public void setClearFlags(boolean color, boolean depth, boolean stencil) {
        this.clearColor = color;
        this.clearDepth = depth;
        this.clearStencil = stencil;
    }

    /**
     * Returns the framebuffer where this ViewPort's scenes are
     * rendered to.
     *
     * @return the framebuffer where this ViewPort's scenes are
     *     rendered to.
     *
     * @see #setOutputFrameBuffer(FrameBuffer)
     */
    public com.jme3.vulkan.pipeline.framebuffer.FrameBuffer<?> getOutputFrameBuffer() {
        return out;
    }

    /**
     * Sets the output framebuffer for the ViewPort.
     *
     * <p>The output framebuffer specifies where the scenes attached
     * to this ViewPort are rendered to. By default, this is <code>null</code>,
     * which indicates the scenes are rendered to the display window.
     *
     * @param out The framebuffer to render scenes to, or null if to render
     *     to the screen.
     */
    public void setOutputFrameBuffer(FrameBuffer out) {
        this.out = out;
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
     * Sets the background color.
     *
     * <p>When the ViewPort's color buffer is cleared
     * (if {@link #setClearColor(boolean) color clearing} is enabled),
     * this specifies the color to which the color buffer is set to.
     * By default, the background color is black without alpha.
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
     * <p>Disabled ViewPorts are skipped by the {@link RenderManager} when
     * rendering. By default, all viewports are enabled.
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
    
    /**
     * Sets the pipeline used by this viewport for rendering.
     * <p>
     * If null, the render manager's default pipeline will be used
     * to render this viewport.
     * <p>
     * default=null
     * 
     * @param pipeline pipeline, or null to use render manager's pipeline
     */
    public void setPipeline(RenderPipeline pipeline) {
        this.pipeline = pipeline;
    }
    
    /**
     * Gets the framegraph used by this viewport for rendering.
     * 
     * @return pipeline
     */
    public RenderPipeline getPipeline() {
        return pipeline;
    }

}
