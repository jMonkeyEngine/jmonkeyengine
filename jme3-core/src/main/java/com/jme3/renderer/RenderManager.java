/*
 * Copyright (c) 2025-2026 jMonkeyEngine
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

import com.jme3.asset.AssetManager;
import com.jme3.light.DefaultLightFilter;
import com.jme3.light.LightFilter;
import com.jme3.light.LightList;
import com.jme3.material.MatParamOverride;
import com.jme3.material.Material;
import com.jme3.material.MaterialDef;
import com.jme3.material.RenderState;
import com.jme3.material.Technique;
import com.jme3.material.TechniqueDef;
import com.jme3.math.FastMath;
import com.jme3.math.Matrix4f;
import com.jme3.post.SceneProcessor;
import com.jme3.profile.AppProfiler;
import com.jme3.profile.AppStep;
import com.jme3.profile.VpStep;
import com.jme3.renderer.pipeline.DefaultPipelineContext;
import com.jme3.renderer.pipeline.ForwardPipeline;
import com.jme3.renderer.pipeline.PipelineContext;
import com.jme3.renderer.pipeline.RenderPipeline;
import com.jme3.renderer.queue.GeometryList;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.shader.Shader;
import com.jme3.shader.UniformBinding;
import com.jme3.shader.UniformBindingManager;
import com.jme3.shader.VarType;
import com.jme3.system.NullRenderer;
import com.jme3.system.Timer;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.FrameBuffer.RenderBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Image.Format;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.ui.Picture;
import com.jme3.util.SafeArrayList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The `RenderManager` is a high-level rendering interface that manages
 * {@link ViewPort}s, {@link SceneProcessor}s, and the overall rendering pipeline.
 * It is responsible for orchestrating the rendering of scenes into various
 * viewports.
 */
public class RenderManager {

    private static final Logger logger = Logger.getLogger(RenderManager.class.getName());

    /**
     * Number of vec4 fragment uniform vectors consumed per light in g_LightData (lightColor, lightData1,
     * lightData2/spotDir).
     */
    private static final int VEC4_UNIFORMS_PER_LIGHT = 3;
    /**
     * Fraction of the total fragment uniform budget reserved for shader parameters other than g_LightData
     * (material params, transforms, etc.). A value of 4 means one quarter is reserved.
     */
    private static final int RESERVED_UNIFORM_FRACTION = 4;
    /**
     * Hard upper limit for reserved uniform budget
     */
    private static final int RESERVED_UNIFORMS_MAX = 16;

    private static final EnumSet<Format> INTEGER_FORMATS = EnumSet.range(Format.R8I, Format.RGBA32UI);

    private final Renderer renderer;
    private final UniformBindingManager uniformBindingManager = new UniformBindingManager();
    private final ArrayList<ViewPort> preViewPorts = new ArrayList<>();
    private final ArrayList<ViewPort> viewPorts = new ArrayList<>();
    private final ArrayList<ViewPort> postViewPorts = new ArrayList<>();
    private final HashMap<Class<? extends PipelineContext>, PipelineContext> contexts = new HashMap<>();
    private final LinkedList<PipelineContext> usedContexts = new LinkedList<>();
    private final LinkedList<RenderPipeline<? extends PipelineContext>> usedPipelines = new LinkedList<>();
    private RenderPipeline<? extends PipelineContext> defaultPipeline = new ForwardPipeline();
    private Camera prevCam = null;
    private boolean prevOrtho;
    private int prevViewportWidth = -1;
    private int prevViewportHeight = -1;
    private int defaultFramebufferWidth = -1;
    private int defaultFramebufferHeight = -1;
    private Material forcedMaterial = null;
    private String forcedTechnique = null;
    private RenderState forcedRenderState = null;
    private Material blitMaterial;
    private Picture blitGeometry;
    private final int[] blitViewport = new int[4];
    private final int[] blitClip = new int[4];
    private final SafeArrayList<MatParamOverride> blitOverrides = new SafeArrayList<>(MatParamOverride.class);
    private SafeArrayList<MatParamOverride> forcedOverrides = new SafeArrayList<>(MatParamOverride.class);

    private final Matrix4f orthoMatrix = new Matrix4f();
    private final LightList filteredLightList = new LightList(null);
    private boolean handleTranslucentBucket = true;
    private AppProfiler prof;
    private LightFilter lightFilter = new DefaultLightFilter();
    private TechniqueDef.LightMode preferredLightMode = TechniqueDef.LightMode.SinglePass;
    private int singlePassLightBatchSize = 1;
    private int maxSinglePassLightBatchSize = 16;
    private final MatParamOverride boundDrawBufferId = new MatParamOverride(VarType.Int, "BoundDrawBuffer", 0);
    private Predicate<Geometry> renderFilter;


    /**
     * Creates a high-level rendering interface over the
     * low-level rendering interface.
     *
     * @param renderer The low-level renderer implementation.
     */
    public RenderManager(Renderer renderer) {
        this.renderer = renderer;
        this.forcedOverrides.add(boundDrawBufferId);
        // register default pipeline context
        contexts.put(PipelineContext.class, new DefaultPipelineContext());
        setMaxSinglePassLightBatchSize(maxSinglePassLightBatchSize);
    }

    /**
     * Gets the default pipeline used when a ViewPort does not have a
     * pipeline already assigned to it.
     *
     * @return The default {@link RenderPipeline}, which is {@link ForwardPipeline} by default.
     */
    public RenderPipeline<? extends PipelineContext> getPipeline() {
        return defaultPipeline;
    }

    /**
     * Sets the default pipeline used when a ViewPort does not have a
     * pipeline already assigned to it.
     * <p>
     * default={@link ForwardPipeline}
     *
     * @param pipeline The default rendering pipeline (not null).
     */
    public void setPipeline(RenderPipeline<? extends PipelineContext> pipeline) {
        assert pipeline != null;
        this.defaultPipeline = pipeline;
    }

    /**
     * Gets the default pipeline context registered under
     * {@link PipelineContext}.
     *
     * @return The default {@link PipelineContext}.
     */
    public PipelineContext getDefaultContext() {
        return getContext(PipelineContext.class);
    }

    /**
     * Gets the pipeline context registered under the given class type.
     *
     * @param type The class type of the context to retrieve.
     * @param <T>  The type of the {@link PipelineContext}.
     * @return The registered context instance, or null if not found.
     */
    @SuppressWarnings("unchecked")
    public <T extends PipelineContext> T getContext(Class<T> type) {
        return (T) contexts.get(type);
    }

    /**
     * Gets the pipeline context registered under the class or creates
     * and registers a new context from the supplier.
     *
     * @param <T>      The type of the {@link PipelineContext}.
     * @param type     The class type under which the context is registered.
     * @param supplier A function interface for creating a new context
     *                 if one is not already registered under the given type.
     * @return The registered or newly created context.
     */
    public <T extends PipelineContext> T getOrCreateContext(Class<T> type, Supplier<T> supplier) {
        T c = getContext(type);
        if (c == null) {
            c = supplier.get();
            registerContext(type, c);
        }
        return c;
    }

    /**
     * Gets the pipeline context registered under the class or creates
     * and registers a new context from the function.
     *
     * @param <T>      The type of the {@link PipelineContext}.
     * @param type     The class type under which the context is registered.
     * @param function A function interface for creating a new context, taking the {@code RenderManager} as an argument,
     *                 if one is not already registered under the given type.
     * @return The registered or newly created context.
     */
    public <T extends PipelineContext> T getOrCreateContext(Class<T> type, Function<RenderManager, T> function) {
        T c = getContext(type);
        if (c == null) {
            c = function.apply(this);
            registerContext(type, c);
        }
        return c;
    }

    /**
     * Registers a pipeline context under the given class type.
     * <p>
     * If another context is already registered under the class, that
     * context will be replaced by the given context.
     *
     * @param type    The class type under which the context is registered.
     * @param context The context instance to register.
     * @param <T>     The type of the {@link PipelineContext}.
     */
    public <T extends PipelineContext> void registerContext(Class<T> type, T context) {
        assert type != null;
        if (context == null) {
            throw new NullPointerException("Context to register cannot be null.");
        }
        contexts.put(type, context);
    }

    /**
     * Gets the application profiler.
     *
     * @return The {@link AppProfiler} instance, or null if none is set.
     */
    public AppProfiler getProfiler() {
        return prof;
    }

    /**
     * Returns the pre ViewPort with the given name.
     *
     * @param viewName The name of the pre ViewPort to look up
     * @return The ViewPort, or null if not found.
     *
     * @see #createPreView(java.lang.String, com.jme3.renderer.Camera)
     */
    public ViewPort getPreView(String viewName) {
        for (int i = 0; i < preViewPorts.size(); i++) {
            if (preViewPorts.get(i).getName().equals(viewName)) {
                return preViewPorts.get(i);
            }
        }
        return null;
    }

    /**
     * Removes the pre ViewPort with the specified name.
     *
     * @param viewName The name of the pre ViewPort to remove
     * @return True if the ViewPort was removed successfully.
     *
     * @see #createPreView(java.lang.String, com.jme3.renderer.Camera)
     */
    public boolean removePreView(String viewName) {
        for (int i = 0; i < preViewPorts.size(); i++) {
            if (preViewPorts.get(i).getName().equals(viewName)) {
                preViewPorts.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes the specified pre ViewPort.
     *
     * @param view The pre ViewPort to remove
     * @return True if the ViewPort was removed successfully.
     *
     * @see #createPreView(java.lang.String, com.jme3.renderer.Camera)
     */
    public boolean removePreView(ViewPort view) {
        return preViewPorts.remove(view);
    }

    /**
     * Returns the main ViewPort with the given name.
     *
     * @param viewName The name of the main ViewPort to look up
     * @return The ViewPort, or null if not found.
     *
     * @see #createMainView(java.lang.String, com.jme3.renderer.Camera)
     */
    public ViewPort getMainView(String viewName) {
        for (int i = 0; i < viewPorts.size(); i++) {
            if (viewPorts.get(i).getName().equals(viewName)) {
                return viewPorts.get(i);
            }
        }
        return null;
    }

    /**
     * Removes the main ViewPort with the specified name.
     *
     * @param viewName The main ViewPort name to remove
     * @return True if the ViewPort was removed successfully.
     *
     * @see #createMainView(java.lang.String, com.jme3.renderer.Camera)
     */
    public boolean removeMainView(String viewName) {
        for (int i = 0; i < viewPorts.size(); i++) {
            if (viewPorts.get(i).getName().equals(viewName)) {
                viewPorts.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes the specified main ViewPort.
     *
     * @param view The main ViewPort to remove
     * @return True if the ViewPort was removed successfully.
     *
     * @see #createMainView(java.lang.String, com.jme3.renderer.Camera)
     */
    public boolean removeMainView(ViewPort view) {
        return viewPorts.remove(view);
    }

    /**
     * Returns the post ViewPort with the given name.
     *
     * @param viewName The name of the post ViewPort to look up
     * @return The ViewPort, or null if not found.
     *
     * @see #createPostView(java.lang.String, com.jme3.renderer.Camera)
     */
    public ViewPort getPostView(String viewName) {
        for (int i = 0; i < postViewPorts.size(); i++) {
            if (postViewPorts.get(i).getName().equals(viewName)) {
                return postViewPorts.get(i);
            }
        }
        return null;
    }

    /**
     * Removes the post ViewPort with the specified name.
     *
     * @param viewName The post ViewPort name to remove
     * @return True if the ViewPort was removed successfully.
     *
     * @see #createPostView(java.lang.String, com.jme3.renderer.Camera)
     */
    public boolean removePostView(String viewName) {
        for (int i = 0; i < postViewPorts.size(); i++) {
            if (postViewPorts.get(i).getName().equals(viewName)) {
                postViewPorts.remove(i);

                return true;
            }
        }
        return false;
    }

    /**
     * Removes the specified post ViewPort.
     *
     * @param view The post ViewPort to remove
     * @return True if the ViewPort was removed successfully.
     *
     * @see #createPostView(java.lang.String, com.jme3.renderer.Camera)
     */
    public boolean removePostView(ViewPort view) {
        return postViewPorts.remove(view);
    }

    /**
     * Returns a read-only list of all pre ViewPorts.
     *
     * @return a read-only list of all pre ViewPorts
     * @see #createPreView(java.lang.String, com.jme3.renderer.Camera)
     */
    public List<ViewPort> getPreViews() {
        return Collections.unmodifiableList(preViewPorts);
    }

    /**
     * Returns a read-only list of all main ViewPorts.
     *
     * @return a read-only list of all main ViewPorts
     * @see #createMainView(java.lang.String, com.jme3.renderer.Camera)
     */
    public List<ViewPort> getMainViews() {
        return Collections.unmodifiableList(viewPorts);
    }

    /**
     * Returns a read-only list of all post ViewPorts.
     *
     * @return a read-only list of all post ViewPorts
     * @see #createPostView(java.lang.String, com.jme3.renderer.Camera)
     */
    public List<ViewPort> getPostViews() {
        return Collections.unmodifiableList(postViewPorts);
    }

    /**
     * Creates a new pre ViewPort, to display the given camera's content.
     *
     * <p>The view will be processed before the main and post viewports.
     *
     * @param viewName the desired viewport name
     * @param cam the Camera to use for rendering (alias created)
     * @return a new instance
     */
    public ViewPort createPreView(String viewName, Camera cam) {
        ViewPort vp = new ViewPort(viewName, cam);
        applyDefaultFramebufferSize(vp);
        preViewPorts.add(vp);
        return vp;
    }

    /**
     * Creates a new main ViewPort, to display the given camera's content.
     *
     * <p>The view will be processed before the post viewports but after
     * the pre viewports.
     *
     * @param viewName the desired viewport name
     * @param cam the Camera to use for rendering (alias created)
     * @return a new instance
     */
    public ViewPort createMainView(String viewName, Camera cam) {
        ViewPort vp = new ViewPort(viewName, cam);
        applyDefaultFramebufferSize(vp);
        viewPorts.add(vp);
        return vp;
    }

    /**
     * Creates a new post ViewPort, to display the given camera's content.
     *
     * <p>The view will be processed after the pre and main viewports.
     *
     * @param viewName the desired viewport name
     * @param cam the Camera to use for rendering (alias created)
     * @return a new instance
     */
    public ViewPort createPostView(String viewName, Camera cam) {
        ViewPort vp = new ViewPort(viewName, cam);
        applyDefaultFramebufferSize(vp);
        postViewPorts.add(vp);
        return vp;
    }

    private void applyDefaultFramebufferSize(ViewPort vp) {
        if (defaultFramebufferWidth > 0 && defaultFramebufferHeight > 0) {
            vp.setRenderTargetSize(defaultFramebufferWidth, defaultFramebufferHeight);
        }
    }

    private void notifyReshape(ViewPort vp, int w, int h) {
        vp.setRenderTargetSize(w, h);
        List<SceneProcessor> processors = vp.getProcessors();
        for (SceneProcessor proc : processors) {
            if (!proc.isInitialized()) {
                proc.initialize(this, vp);
            } else {
                proc.reshape(vp, w, h);
            }
        }
    }

    @Deprecated
    private void notifyRescale(ViewPort vp, float x, float y) {
        List<SceneProcessor> processors = vp.getProcessors();
        for (SceneProcessor proc : processors) {
            if (!proc.isInitialized()) {
                proc.initialize(this, vp);
            } else {
                proc.rescale(vp, x, y);
            }
        }
    }

    /**
     * Internal use only.
     * Updates the resolution of all on-screen cameras to match
     * the given width and height.
     *
     * @param w the new width (in pixels)
     * @param h the new height (in pixels)
     */
    public void notifyReshape(int w, int h) {
        notifyReshape(w, h, w, h);
    }

    /**
     * Internal use only.
     * Updates logical on-screen camera sizes while keeping the physical size of
     * the default framebuffer available for viewport and post-processing work.
     *
     * @param logicalWidth the logical application width
     * @param logicalHeight the logical application height
     * @param framebufferWidth the physical default framebuffer width
     * @param framebufferHeight the physical default framebuffer height
     */
    public void notifyReshape(int logicalWidth, int logicalHeight, int framebufferWidth, int framebufferHeight) {
        prevCam = null;
        int surfaceWidth = Math.max(framebufferWidth, 1);
        int surfaceHeight = Math.max(framebufferHeight, 1);
        defaultFramebufferWidth = surfaceWidth;
        defaultFramebufferHeight = surfaceHeight;
        reshapeViewPorts(preViewPorts, logicalWidth, logicalHeight, surfaceWidth, surfaceHeight);
        reshapeViewPorts(viewPorts, logicalWidth, logicalHeight, surfaceWidth, surfaceHeight);
        reshapeViewPorts(postViewPorts, logicalWidth, logicalHeight, surfaceWidth, surfaceHeight);
    }

    private void reshapeViewPorts(List<ViewPort> viewPorts, int logicalWidth, int logicalHeight,
                                  int surfaceWidth, int surfaceHeight) {
        for (ViewPort vp : viewPorts) {
            FrameBuffer frameBuffer = vp.getOutputFrameBuffer();
            if (vp.isResizeWithDefaultFramebuffer() || frameBuffer == null) {
                Camera cam = vp.getCamera();
                cam.resize(logicalWidth, logicalHeight, true);
                notifyReshape(vp, surfaceWidth, surfaceHeight);
            } else {
                notifyReshape(vp, getFrameBufferWidth(frameBuffer, logicalWidth),
                        getFrameBufferHeight(frameBuffer, logicalHeight));
            }
        }
    }

    private int getFrameBufferWidth(FrameBuffer frameBuffer, int fallbackWidth) {
        return frameBuffer.getWidth() > 0 ? frameBuffer.getWidth() : fallbackWidth;
    }

    private int getFrameBufferHeight(FrameBuffer frameBuffer, int fallbackHeight) {
        return frameBuffer.getHeight() > 0 ? frameBuffer.getHeight() : fallbackHeight;
    }

    /**
     * Internal use only.
     * Updates the scale of all on-screen ViewPorts
     *
     * @deprecated Display scale changes are handled by {@link #notifyReshape(int, int, int, int)}
     * using logical and framebuffer sizes. Built-in contexts no longer call
     * this method.
     *
     * @param x the new horizontal scale
     * @param y the new vertical scale
     */
    @Deprecated
    public void notifyRescale(float x, float y) {
        for (ViewPort vp : preViewPorts) {
            notifyRescale(vp, x, y);
        }
        for (ViewPort vp : viewPorts) {
            notifyRescale(vp, x, y);
        }
        for (ViewPort vp : postViewPorts) {
            notifyRescale(vp, x, y);
        }
    }

    /**
     * Sets a material that will be forced on all rendered geometries.
     * This can be used for debugging (e.g., solid color) or special effects.
     *
     * @param forcedMaterial The material to force, or null to disable forcing.
     */
    public void setForcedMaterial(Material forcedMaterial) {
        this.forcedMaterial = forcedMaterial;
    }

    /**
     * Gets the forced material that overrides materials set on geometries.
     *
     * @return The forced {@link Material}, or null if no material is forced.
     */
    public Material getForcedMaterial() {
        return forcedMaterial;
    }

    /**
     * Returns the forced render state previously set with
     * {@link #setForcedRenderState(com.jme3.material.RenderState) }.
     *
     * @return the forced render state
     */
    public RenderState getForcedRenderState() {
        return forcedRenderState;
    }

    /**
     * Sets the render state to use for all future objects.
     * This overrides the render state set on the material and instead
     * forces this render state to be applied for all future materials
     * rendered. Set to null to return to normal functionality.
     *
     * @param forcedRenderState The forced render state to set, or null
     *     to return to normal
     */
    public void setForcedRenderState(RenderState forcedRenderState) {
        this.forcedRenderState = forcedRenderState;
    }

    /**
     * Sets the timer that should be used to query the time based
     * {@link UniformBinding}s for material world parameters.
     *
     * @param timer The timer to query time world parameters
     */
    public void setTimer(Timer timer) {
        uniformBindingManager.setTimer(timer);
    }

    /**
     * Sets an AppProfiler hook that will be called back for
     * specific steps within a single update frame.  Value defaults
     * to null.
     *
     * @param prof the AppProfiler to use (alias created, default=null)
     */
    public void setAppProfiler(AppProfiler prof) {
        this.prof = prof;
    }

    /**
     * Returns the name of the forced technique.
     *
     * @return The name of the forced technique, or null if none is forced.
     * @see #setForcedTechnique(java.lang.String)
     */
    public String getForcedTechnique() {
        return forcedTechnique;
    }

    /**
     * Sets the forced technique to use when rendering geometries.
     *
     * <p>If the specified technique name is available on the geometry's
     * material, then it is used, otherwise, the
     * {@link #setForcedMaterial(com.jme3.material.Material) forced material} is used.
     * If a forced material is not set and the forced technique name cannot
     * be found on the material, the geometry will <em>not</em> be rendered.
     *
     * @param forcedTechnique The technique to force, or null to disable forcing.
     * @see #renderGeometry(com.jme3.scene.Geometry)
     */
    public void setForcedTechnique(String forcedTechnique) {
        this.forcedTechnique = forcedTechnique;
    }

    /**
     * Adds a forced material parameter to use when rendering geometries.
     * <p>
     * The provided parameter takes precedence over parameters set on the
     * material or any overrides that exist in the scene graph that have the
     * same name.
     *
     * @param override The material parameter override to add.
     * @see #removeForcedMatParam(com.jme3.material.MatParamOverride)
     */
    public void addForcedMatParam(MatParamOverride override) {
        forcedOverrides.add(override);
    }

    /**
     * Removes a material parameter override.
     *
     * @param override The material parameter override to remove.
     * @see #addForcedMatParam(com.jme3.material.MatParamOverride)
     */
    public void removeForcedMatParam(MatParamOverride override) {
        forcedOverrides.remove(override);
    }

    /**
     * Gets the forced material parameters applied to rendered geometries.
     *
     * <p>Forced parameters can be added via
     * {@link #addForcedMatParam(com.jme3.material.MatParamOverride)} or removed
     * via {@link #removeForcedMatParam(com.jme3.material.MatParamOverride)}.
     *
     * @return The forced material parameters.
     */
    public SafeArrayList<MatParamOverride> getForcedMatParams() {
        return forcedOverrides;
    }

    /**
     * Enables or disables alpha-to-coverage.
     *
     * <p>When alpha to coverage is enabled and the renderer implementation
     * supports it, then alpha blending will be replaced with alpha dissolve
     * if multi-sampling is also set on the renderer.
     * This feature allows avoiding of alpha blending artifacts due to
     * lack of triangle-level back-to-front sorting.
     *
     * @param value True to enable alpha-to-coverage, false otherwise.
     */
    public void setAlphaToCoverage(boolean value) {
        renderer.setAlphaToCoverage(value);
    }

    /**
     * True if the translucent bucket should automatically be rendered
     * by the RenderManager.
     *
     * @return true if the translucent bucket is rendered
     *
     * @see #setHandleTranslucentBucket(boolean)
     */
    public boolean isHandleTranslucentBucket() {
        return handleTranslucentBucket;
    }

    /**
     * Enables or disables rendering of the
     * {@link Bucket#Translucent translucent bucket}
     * by the RenderManager. The default is enabled.
     *
     * @param handleTranslucentBucket true to render the translucent bucket
     */
    public void setHandleTranslucentBucket(boolean handleTranslucentBucket) {
        this.handleTranslucentBucket = handleTranslucentBucket;
    }

    /**
     * Internal use only. Sets the world matrix to use for future
     * rendering. This has no effect unless objects are rendered manually
     * using {@link Material#render(com.jme3.scene.Geometry, com.jme3.renderer.RenderManager) }.
     * Using {@link #renderGeometry(com.jme3.scene.Geometry) } will
     * override this value.
     *
     * @param mat The world matrix to set
     */
    public void setWorldMatrix(Matrix4f mat) {
        uniformBindingManager.setWorldMatrix(mat);
    }

    /**
     * Internal use only.
     * Updates the given list of uniforms with {@link UniformBinding uniform bindings}
     * based on the current world state.
     *
     * @param shader (not null)
     */
    public void updateUniformBindings(Shader shader) {
        uniformBindingManager.updateUniformBindings(shader);
    }

    /**
     * Renders the given geometry.
     *
     * <p>First the proper world matrix is set, if
     * the geometry's {@link Geometry#setIgnoreTransform(boolean) ignore transform}
     * feature is enabled, the identity world matrix is used, otherwise, the
     * geometry's {@link Geometry#getWorldMatrix() world transform matrix} is used.
     *
     * <p>Once the world matrix is applied, the proper material is chosen for rendering.
     * If a {@link #setForcedMaterial(com.jme3.material.Material) forced material} is
     * set on this RenderManager, then it is used for rendering the geometry,
     * otherwise, the {@link Geometry#getMaterial() geometry's material} is used.
     *
     * <p>If a {@link #setForcedTechnique(java.lang.String) forced technique} is
     * set on this RenderManager, then it is selected automatically
     * on the geometry's material and is used for rendering. Otherwise, one
     * of the {@link com.jme3.material.MaterialDef#getTechniqueDefsNames() default techniques} is
     * used.
     *
     * <p>If a {@link #setForcedRenderState(com.jme3.material.RenderState) forced
     * render state} is set on this RenderManager, then it is used
     * for rendering the material, and the material's own render state is ignored.
     * Otherwise, the material's render state is used as intended.
     *
     * @param geom The geometry to render
     *
     * @see Technique
     * @see RenderState
     * @see com.jme3.material.Material#selectTechnique(java.lang.String, com.jme3.renderer.RenderManager)
     * @see com.jme3.material.Material#render(com.jme3.scene.Geometry, com.jme3.renderer.RenderManager)
     */
    public void renderGeometry(Geometry geom) {

        if (renderFilter != null && !renderFilter.test(geom)) {
            return;
        }

        LightList lightList = geom.getWorldLightList();
        if (lightFilter != null) {
            filteredLightList.clear();
            lightFilter.filterLights(geom, filteredLightList);
            lightList = filteredLightList;
        }

        renderGeometry(geom, lightList);
    }

    /**
     * Copies color attachment zero to attachment zero, leaving depth untouched.
     *
     * @param source the framebuffer to read (not null)
     * @param destination the framebuffer to write, or null for the physical window
     */
    public void blitFrameBuffer(FrameBuffer source, FrameBuffer destination) {
        blitFrameBuffer(source, destination, 0, 0, false);
    }

    /**
     * Copies entire attachments using the renderer's native framebuffer blit.
     * Depth formats must match. Multisample resolves use the driver's depth
     * resolve and require equal source and destination dimensions.
     *
     * @param source the framebuffer to read (not null)
     * @param destination the framebuffer to write, or null for the physical window
     * @param sourceAttachment the color attachment to read
     * @param destinationAttachment the color attachment to write (zero for the window)
     * @param withDepth whether to copy depth as well
     * @throws IllegalArgumentException for incompatible targets or feedback
     * @throws UnsupportedOperationException if the renderer cannot perform the copy
     */
    public void blitFrameBuffer(FrameBuffer source, FrameBuffer destination, int sourceAttachment,
            int destinationAttachment, boolean withDepth) {
        blit(source, destination, sourceAttachment, destinationAttachment, withDepth, null, false,
                source.getSamples(), defaultFramebufferWidth, defaultFramebufferHeight);
    }

    /**
     * Draws color attachment zero into attachment zero without sRGB conversion
     * or depth writes. The sample count is taken from the source.
     *
     * @param assetManager loads the blit material on first use
     * @param source the framebuffer to sample (not null)
     * @param destination the framebuffer to write, or null for the physical window
     */
    public void blitFrameBufferWithShader(AssetManager assetManager, FrameBuffer source,
            FrameBuffer destination) {
        blitFrameBufferWithShader(assetManager, source, destination, false, source.getSamples());
    }

    /**
     * Draws color attachment zero into attachment zero, leaving depth untouched.
     *
     * @param assetManager loads the blit material on first use
     * @param source the framebuffer to sample (not null)
     * @param destination the framebuffer to write, or null for the physical window
     * @param srgb whether to convert linear RGB to sRGB in the shader
     * @param samples the source sample count (one for a regular texture)
     */
    public void blitFrameBufferWithShader(AssetManager assetManager, FrameBuffer source,
            FrameBuffer destination, boolean srgb, int samples) {
        blitFrameBufferWithShader(assetManager, source, destination, 0, 0, false, srgb, samples);
    }

    /**
     * Draws selected attachments without sRGB conversion, using the source sample count.
     *
     * @param assetManager loads the blit material on first use
     * @param source the framebuffer to sample (not null)
     * @param destination the framebuffer to write, or null for the physical window
     * @param sourceAttachment the color attachment to sample
     * @param destinationAttachment the color attachment to write (zero for the window)
     * @param withDepth whether to copy depth (sample zero for multisampled textures)
     */
    public void blitFrameBufferWithShader(AssetManager assetManager, FrameBuffer source,
            FrameBuffer destination, int sourceAttachment, int destinationAttachment, boolean withDepth) {
        blitFrameBufferWithShader(assetManager, source, destination, sourceAttachment, destinationAttachment,
                withDepth, false, source.getSamples());
    }

    /**
     * Draws the selected color texture over the entire destination. Sources must
     * be base-level 2D textures. Multisampled color is averaged and depth uses
     * sample zero. Single-sample textures use their configured filtering.
     * Copying depth requires a sampleable depth texture and fragment depth output
     * (OpenGL or OpenGL ES 3.0 and later). Stencil is never copied.
     *
     * @param assetManager loads the blit material on first use
     * @param source the framebuffer to sample (not null)
     * @param destination the framebuffer to write, or null for the physical window
     * @param sourceAttachment the color attachment to sample
     * @param destinationAttachment the color attachment to write (zero for the window)
     * @param withDepth whether to write the sampled depth unconditionally
     * @param srgb whether to convert linear RGB to sRGB in the shader
     * @param samples the source sample count (one for a regular texture)
     * @throws IllegalArgumentException for incompatible targets or feedback
     * @throws UnsupportedOperationException if the required features are unavailable
     */
    public void blitFrameBufferWithShader(AssetManager assetManager, FrameBuffer source,
            FrameBuffer destination, int sourceAttachment, int destinationAttachment, boolean withDepth,
            boolean srgb, int samples) {
        blit(source, destination, sourceAttachment, destinationAttachment, withDepth,
                Objects.requireNonNull(assetManager), srgb, samples,
                defaultFramebufferWidth, defaultFramebufferHeight);
    }

    /**
     * Presents color attachment zero when the window size differs from the
     * application's render resolution, bypassing any main framebuffer override.
     *
     * @param assetManager loads the blit material on first use
     * @param source the framebuffer to sample (not null)
     * @param windowWidth the physical window width in pixels
     * @param windowHeight the physical window height in pixels
     * @param srgb whether to convert linear RGB to sRGB in the shader
     */
    public void blitFrameBufferWithShader(AssetManager assetManager, FrameBuffer source,
            int windowWidth, int windowHeight, boolean srgb) {
        if (windowWidth <= 0 || windowHeight <= 0) {
            throw new IllegalArgumentException("Invalid window dimensions");
        }
        blit(source, null, 0, 0, false, Objects.requireNonNull(assetManager), srgb, source.getSamples(),
                windowWidth, windowHeight);
    }

    private void blit(FrameBuffer source, FrameBuffer destination, int sourceAttachment,
            int destinationAttachment, boolean withDepth, AssetManager assets, boolean srgb, int samples,
            int windowWidth, int windowHeight) {
        int width = destination == null ? windowWidth : destination.getWidth();
        int height = destination == null ? windowHeight : destination.getHeight();
        if (width <= 0 || height <= 0) {
            width = prevViewportWidth > 0 ? prevViewportWidth : source.getWidth();
            height = prevViewportHeight > 0 ? prevViewportHeight : source.getHeight();
        }
        boolean shader = assets != null;
        validateBlit(source, destination, sourceAttachment, destinationAttachment,
                withDepth, shader, samples, width, height);

        int read = source.getTargetIndex();
        int draw = destination == null ? 0 : destination.getTargetIndex();
        boolean viewport = renderer.getViewPort(blitViewport);
        boolean clipped = renderer.getClipRect(blitClip);
        FrameBuffer override = renderer.getMainFrameBufferOverride();
        FrameBuffer previous = renderer.getCurrentFrameBuffer();
        try {
            if (override != null) {
                // The override masks the actual binding during an offscreen pass.
                renderer.setMainFrameBufferOverride(null);
                previous = renderer.getCurrentFrameBuffer();
            }
            renderer.clearClipRect();
            if (draw != destinationAttachment) {
                destination.setTargetIndex(destinationAttachment);
            }
            if (shader) {
                renderer.setFrameBuffer(destination);
                renderer.setViewPort(0, 0, width, height);
                drawBlit(assets, source, sourceAttachment, destinationAttachment, withDepth, srgb, samples);
            } else {
                if (read != sourceAttachment) {
                    source.setTargetIndex(sourceAttachment);
                }
                if (destination == null) {
                    renderer.setViewPort(0, 0, width, height);
                }
                renderer.copyFrameBuffer(source, destination, true, withDepth);
            }
        } finally {
            restoreBlitTarget(source, read);
            restoreBlitTarget(destination, draw);
            try {
                renderer.setFrameBuffer(previous);
            } finally {
                restoreBlitViewport(override, viewport, clipped);
            }
        }
    }

    /**
     * Checks the blit before changing renderer state or attachment selection.
     */
    private void validateBlit(FrameBuffer source, FrameBuffer destination,
            int sourceAttachment, int destinationAttachment, boolean withDepth, boolean shader,
            int samples, int width, int height) {
        EnumSet<Caps> caps = renderer.getCaps();
        if (!caps.contains(Caps.FrameBuffer) || (!shader && !caps.contains(Caps.FrameBufferBlit))) {
            throw new UnsupportedOperationException("Framebuffer blit unavailable");
        }
        if (source == destination) {
            throw new IllegalArgumentException("Cannot blit a framebuffer into itself");
        }
        if (samples < 1 || samples != source.getSamples()) {
            throw new IllegalArgumentException("Sample count must match the source framebuffer");
        }
        RenderBuffer color = validateBlitColorTarget(source, sourceAttachment);
        RenderBuffer output = validateBlitColorTarget(destination, destinationAttachment);
        checkBlitFeedback(color, destination);
        if (withDepth) {
            if (source.getDepthTarget() == null
                    || (destination != null && destination.getDepthTarget() == null)) {
                throw new IllegalArgumentException("Missing depth attachment");
            }
            checkBlitFeedback(source.getDepthTarget(), destination);
        }

        if (shader) {
            validateBlitTexture(source, color, false);
            if (withDepth) {
                if (!caps.contains(Caps.DepthTexture)
                        || (caps.contains(Caps.OpenGLES20) && !caps.contains(Caps.OpenGLES30))) {
                    throw new UnsupportedOperationException("Depth blit requires fragment depth output");
                }
                validateBlitTexture(source, source.getDepthTarget(), true);
            }
        } else {
            if (withDepth && destination != null
                    && source.getDepthTarget().getFormat() != destination.getDepthTarget().getFormat()) {
                throw new IllegalArgumentException("Native depth blits require matching depth formats");
            }
            int targetSamples = destination == null ? 1 : destination.getSamples();
            if (samples > 1 || targetSamples > 1) {
                if (width != source.getWidth() || height != source.getHeight()
                        || (samples > 1 && targetSamples > 1 && samples != targetSamples)) {
                    throw new IllegalArgumentException("Incompatible multisample blit dimensions or samples");
                }
                if (caps.contains(Caps.OpenGLES20) && (targetSamples > 1
                        || (output != null && color.getFormat() != output.getFormat()))) {
                    throw new UnsupportedOperationException("ES requires a matching resolve target");
                }
            }
        }
    }

    private RenderBuffer validateBlitColorTarget(FrameBuffer buffer, int index) {
        if (index < 0 || index >= (buffer == null ? 1 : buffer.getNumColorTargets())) {
            throw new IllegalArgumentException("Invalid color attachment " + index);
        }
        if (buffer == null) {
            return null;
        }
        int maxAttachments = renderer.getLimits().getOrDefault(Limits.FrameBufferAttachments, 1);
        int maxDrawBuffers = renderer.getLimits().getOrDefault(Limits.FrameBufferMrtAttachments, 1);
        if (buffer.getNumColorTargets() > maxAttachments || index >= maxDrawBuffers
                || (index > 0 && !renderer.getCaps().contains(Caps.FrameBufferMRT))) {
            throw new UnsupportedOperationException("Unsupported color attachment " + index);
        }
        if (buffer.getSamples() > 1 && (!renderer.getCaps().contains(Caps.FrameBufferMultisample)
                || buffer.getSamples() > renderer.getLimits().getOrDefault(Limits.FrameBufferSamples, 1))) {
            throw new UnsupportedOperationException("Unsupported framebuffer sample count");
        }
        RenderBuffer target = buffer.getColorTarget(index);
        Format format = target.getFormat();
        if (format.isDepthFormat() || format.isCompressed() || INTEGER_FORMATS.contains(format)) {
            throw new IllegalArgumentException("Expected normalized or floating-point color, got " + format);
        }
        if (target.getTexture() != null) {
            Image image = target.getTexture().getImage();
            if (image == null || image.getFormat() != format
                    || image.getMultiSamples() != buffer.getSamples()) {
                throw new IllegalArgumentException("Incompatible color texture");
            }
        }
        return target;
    }

    private void validateBlitTexture(FrameBuffer source, RenderBuffer target, boolean depth) {
        Texture texture = target.getTexture();
        if (!(texture instanceof Texture2D) || target.getLevel() != 0
                || target.getLayer() != -1 || target.getFace() != -1
                || texture.getShadowCompareMode() != Texture.ShadowCompareMode.Off) {
            throw new IllegalArgumentException("Expected a base-level 2D texture without shadow comparison");
        }
        Image image = texture.getImage();
        int samples = source.getSamples();
        if (image == null || image.getMultiSamples() != samples || image.getFormat().isDepthFormat() != depth
                || image.getWidth() != source.getWidth() || image.getHeight() != source.getHeight()) {
            throw new IllegalArgumentException("Incompatible source texture");
        }
        if (samples > 1) {
            EnumSet<Caps> caps = renderer.getCaps();
            Limits limit = depth ? Limits.DepthTextureSamples : Limits.ColorTextureSamples;
            if (!caps.contains(Caps.TextureMultisample)
                    || !(caps.contains(Caps.GLSL150) || caps.contains(Caps.GLSL310))
                    || samples > renderer.getLimits().getOrDefault(limit, 1)) {
                throw new UnsupportedOperationException("Multisample texture sampling unavailable");
            }
        }
    }

    private static void checkBlitFeedback(RenderBuffer input, FrameBuffer destination) {
        if (destination == null || input.getTexture() == null) {
            return;
        }
        Image image = input.getTexture().getImage();
        for (int i = 0; i < destination.getNumColorTargets(); i++) {
            Texture texture = destination.getColorTarget(i).getTexture();
            if (texture != null && texture.getImage() == image) {
                throw new IllegalArgumentException("Source image attached to the destination");
            }
        }
        RenderBuffer depth = destination.getDepthTarget();
        if (depth != null && depth.getTexture() != null && depth.getTexture().getImage() == image) {
            throw new IllegalArgumentException("Source depth attached to the destination");
        }
    }

    private void restoreBlitViewport(FrameBuffer override, boolean viewport, boolean clipped) {
        try {
            if (override != null) {
                renderer.setMainFrameBufferOverride(override);
            }
        } finally {
            // A framebuffer bind can reset the viewport. Restore pixel bounds last.
            if (viewport) {
                renderer.setViewPort(blitViewport[0], blitViewport[1], blitViewport[2], blitViewport[3]);
            } else if (prevCam != null) {
                setViewPort(prevCam, prevViewportWidth, prevViewportHeight);
            }
            if (clipped) {
                renderer.setClipRect(blitClip[0], blitClip[1], blitClip[2], blitClip[3]);
            } else if (viewport) {
                renderer.clearClipRect();
            }
        }
    }

    private static void restoreBlitTarget(FrameBuffer buffer, int index) {
        if (buffer != null && buffer.getTargetIndex() != index) {
            if (index < 0) {
                buffer.setMultiTarget(true);
            } else {
                buffer.setTargetIndex(index);
            }
        }
    }

    private void drawBlit(AssetManager assets, FrameBuffer source, int sourceAttachment,
            int destinationAttachment, boolean withDepth, boolean srgb, int samples) {
        if (blitMaterial == null) {
            blitMaterial = new Material(assets, "Common/MatDefs/Blit/Blit.j3md");
            blitGeometry = new Picture("Framebuffer blit");
            blitGeometry.setMaterial(blitMaterial);
            blitGeometry.updateGeometricState();
        }
        Texture color = source.getColorTarget(sourceAttachment).getTexture();
        Texture depth = withDepth ? source.getDepthTarget().getTexture() : null;
        if (blitMaterial.getParamValue("Texture") != color) {
            blitMaterial.setTexture("Texture", color);
        }
        if (blitMaterial.getParamValue("DepthTexture") != depth) {
            blitMaterial.setTexture("DepthTexture", depth);
        }
        blitMaterial.setBoolean("Srgb", srgb);
        blitMaterial.setInt("BoundDrawBuffer", destinationAttachment);
        if (samples > 1) {
            blitMaterial.setInt("NumSamples", samples);
        } else {
            blitMaterial.clearParam("NumSamples");
        }
        RenderState state = blitMaterial.getAdditionalRenderState();
        state.setDepthTest(withDepth);
        state.setDepthWrite(withDepth);
        state.setDepthFunc(RenderState.TestFunction.Always);

        // Blit.vert operates in clip space. Leave the camera and its projection untouched.
        RenderState previousState = forcedRenderState;
        SafeArrayList<MatParamOverride> overrides = forcedOverrides;
        try {
            forcedRenderState = null;
            forcedOverrides = blitOverrides;
            blitMaterial.render(blitGeometry, this);
        } finally {
            forcedOverrides = overrides;
            forcedRenderState = previousState;
        }
    }

    /**
     * Auto-scale singlePassLightBatchSize exponentially (powers of 2) up to maxSinglePassLightBatchSize only
     * when a tecnique needs it
     * 
     * @param tech
     * @param nLights
     */
    private void maybeResizeLightBatch(TechniqueDef tech, int nLights) {
        boolean isSPL = tech.getLightMode() == TechniqueDef.LightMode.SinglePass || tech.getLightMode() == TechniqueDef.LightMode.SinglePassAndImageBased;
        if (isSPL && nLights > singlePassLightBatchSize && singlePassLightBatchSize < maxSinglePassLightBatchSize) {
            singlePassLightBatchSize = Math.min(FastMath.nearestPowerOfTwo(nLights), maxSinglePassLightBatchSize);
        }
    }

    /**
     * Renders a single {@link Geometry} with a specific list of lights.
     * This method applies the world transform, handles forced materials and techniques,
     * and manages the `BoundDrawBuffer` parameter for multi-target frame buffers.
     *
     * @param geom The {@link Geometry} to render.
     * @param lightList The {@link LightList} containing the lights that affect this geometry.
     */
    public void renderGeometry(Geometry geom, LightList lightList) {

        if (renderFilter != null && !renderFilter.test(geom)) {
            return;
        }

        this.renderer.pushDebugGroup(geom.getName());
        if (geom.isIgnoreTransform()) {
            setWorldMatrix(Matrix4f.IDENTITY);
        } else {
            setWorldMatrix(geom.getWorldMatrix());
        }

        // Use material override to pass the current target index (used in api such as GL ES
        // that do not support glDrawBuffer)
        FrameBuffer currentFb = this.renderer.getCurrentFrameBuffer();
        if (currentFb != null && !currentFb.isMultiTarget()) {
            this.boundDrawBufferId.setValue(currentFb.getTargetIndex());
        }

        Material material = geom.getMaterial();

        // If forcedTechnique exists, we try to force it for the render.
        // If it does not exist in the mat def, we check for forcedMaterial and render the geom if not null.
        // Otherwise, the geometry is not rendered.
        if (forcedTechnique != null) {
            MaterialDef matDef = material.getMaterialDef();
            if (matDef.getTechniqueDefs(forcedTechnique) != null) {

                Technique activeTechnique = material.getActiveTechnique();

                String previousTechniqueName = activeTechnique != null
                        ? activeTechnique.getDef().getName()
                        : TechniqueDef.DEFAULT_TECHNIQUE_NAME;

                geom.getMaterial().selectTechnique(forcedTechnique, this);
                //saving forcedRenderState for future calls
                RenderState tmpRs = forcedRenderState;
                if (geom.getMaterial().getActiveTechnique().getDef().getForcedRenderState() != null) {
                    //forcing forced technique renderState
                    forcedRenderState = geom.getMaterial().getActiveTechnique().getDef().getForcedRenderState();
                }
                
                // use geometry's material
                material.render(geom, lightList, this);
                
                // resize light batch if needed before rendering
                maybeResizeLightBatch(geom.getMaterial().getActiveTechnique().getDef(), lightList.size());
                material.selectTechnique(previousTechniqueName, this);

                //restoring forcedRenderState
                forcedRenderState = tmpRs;

                //Reverted this part from revision 6197
                // If forcedTechnique does not exist and forcedMaterial is not set,
                // the geometry MUST NOT be rendered.
            } else if (forcedMaterial != null) {
                // use forced material
                forcedMaterial.render(geom, lightList, this);

                // resize light batch if needed before rendering
                maybeResizeLightBatch(forcedMaterial.getActiveTechnique().getDef(), lightList.size());
            }
        } else if (forcedMaterial != null) {
            // use forced material
            forcedMaterial.render(geom, lightList, this);
            // resize light batch if needed before rendering
            maybeResizeLightBatch(forcedMaterial.getActiveTechnique().getDef(), lightList.size());
        } else {
            material.render(geom, lightList, this);
            // resize light batch if needed before rendering
            maybeResizeLightBatch(geom.getMaterial().getActiveTechnique().getDef(), lightList.size());
        }
        this.renderer.popDebugGroup();
    }

    /**
     * Renders the given GeometryList.
     *
     * <p>For every geometry in the list, the
     * {@link #renderGeometry(com.jme3.scene.Geometry) } method is called.
     *
     * @param gl The geometry list to render.
     *
     * @see GeometryList
     * @see #renderGeometry(com.jme3.scene.Geometry)
     */
    public void renderGeometryList(GeometryList gl) {
        for (int i = 0; i < gl.size(); i++) {
            renderGeometry(gl.get(i));
        }
    }

    /**
     * Preloads a scene for rendering.
     *
     * <p>After invocation of this method, the underlying
     * renderer would have uploaded any textures, shaders and meshes
     * used by the given scene to the video driver.
     * Using this method is useful when wishing to avoid the initial pause
     * when rendering a scene for the first time. Note that it is not
     * guaranteed that the underlying renderer will actually choose to upload
     * the data to the GPU so some pause is still to be expected.
     *
     * @param scene The scene to preload
     */
    public void preloadScene(Spatial scene) {
        if (scene instanceof Node) {
            // recurse for all children
            Node n = (Node) scene;
            List<Spatial> children = n.getChildren();
            for (int i = 0; i < children.size(); i++) {
                preloadScene(children.get(i));
            }
        } else if (scene instanceof Geometry) {
            // addUserEvent to the render queue
            Geometry gm = (Geometry) scene;
            if (gm.getMaterial() == null) {
                throw new IllegalStateException("No material is set for Geometry: " + gm.getName());
            }

            gm.getMaterial().preload(this, gm);
            Mesh mesh = gm.getMesh();
            if (mesh != null
                    && mesh.getVertexCount() != 0
                    && mesh.getTriangleCount() != 0) {
                for (VertexBuffer vb : mesh.getBufferList().getArray()) {
                    if (vb.getData() != null && vb.getUsage() != VertexBuffer.Usage.CpuOnly) {
                        renderer.updateBufferData(vb);
                    }
                }
            }
        }
    }

    /**
     * Flattens the given scene graph into the ViewPort's RenderQueue,
     * checking for culling as the call goes down the graph recursively.
     *
     * <p>First, the scene is checked for culling based on the <code>Spatial</code>s
     * {@link Spatial#setCullHint(com.jme3.scene.Spatial.CullHint) cull hint},
     * if the camera frustum contains the scene, then this method is recursively
     * called on its children.
     *
     * <p>When the scene's leaves or {@link Geometry geometries} are reached,
     * they are each enqueued into the
     * {@link ViewPort#getQueue() ViewPort's render queue}.
     *
     * <p>In addition to enqueuing the visible geometries, this method
     * also scenes which cast or receive shadows, by putting them into the
     * RenderQueue's
     * {@link RenderQueue#addToQueue(com.jme3.scene.Geometry, com.jme3.renderer.queue.RenderQueue.Bucket)
     * shadow queue}. Each Spatial which has its
     * {@link Spatial#setShadowMode(com.jme3.renderer.queue.RenderQueue.ShadowMode) shadow mode}
     * set to not off, will be put into the appropriate shadow queue, note that
     * this process does not check for frustum culling on any
     * {@link ShadowMode#Cast shadow casters}, as they don't have to be
     * in the eye camera frustum to cast shadows on objects that are inside it.
     *
     * @param scene The scene to flatten into the queue
     * @param vp The ViewPort provides the {@link ViewPort#getCamera() camera}
     *     used for culling and the {@link ViewPort#getQueue() queue} used to
     *     contain the flattened scene graph.
     */
    public void renderScene(Spatial scene, ViewPort vp) {
        // reset of the camera plane state for proper culling
        // (must be 0 for the first note of the scene to be rendered)
        vp.getCamera().setPlaneState(0);
        // queue the scene for rendering
        renderSubScene(scene, vp);
    }

    /**
     * Recursively renders the scene.
     *
     * @param scene the scene to be rendered (not null)
     * @param vp the ViewPort to render in (not null)
     */
    private void renderSubScene(Spatial scene, ViewPort vp) {
        // check culling first
        if (!scene.checkCulling(vp.getCamera())) {
            return;
        }
        scene.runControlRender(this, vp);
        if (scene instanceof Node) {
            // Recurse for all children
            Node n = (Node) scene;
            List<Spatial> children = n.getChildren();
            // Saving cam state for culling
            int camState = vp.getCamera().getPlaneState();
            for (int i = 0; i < children.size(); i++) {
                // Restoring cam state before proceeding children recursively
                vp.getCamera().setPlaneState(camState);
                renderSubScene(children.get(i), vp);
            }
        } else if (scene instanceof Geometry) {
            // addUserEvent to the render queue
            Geometry gm = (Geometry) scene;
            if (gm.getMaterial() == null) {
                throw new IllegalStateException("No material is set for Geometry: " + gm.getName());
            }
            vp.getQueue().addToQueue(gm, scene.getQueueBucket());
        }
    }

    /**
     * Returns the camera currently used for rendering.
     *
     * <p>The camera can be set with {@link #setCamera(com.jme3.renderer.Camera, boolean) }.
     *
     * @return the camera currently used for rendering.
     */
    public Camera getCurrentCamera() {
        return prevCam;
    }

    /**
     * The renderer implementation used for rendering operations.
     *
     * @return The renderer implementation
     *
     * @see #RenderManager(com.jme3.renderer.Renderer)
     * @see Renderer
     */
    public Renderer getRenderer() {
        return renderer;
    }

    /**
     * Flushes the ViewPort's {@link ViewPort#getQueue() render queue}
     * by rendering each of its visible buckets.
     * By default, the queues will be cleared automatically after rendering,
     * so there's no need to clear them manually.
     *
     * @param vp The ViewPort of which the queue will be flushed
     *
     * @see RenderQueue#renderQueue(com.jme3.renderer.queue.RenderQueue.Bucket,
     *     com.jme3.renderer.RenderManager, com.jme3.renderer.Camera)
     * @see #renderGeometryList(com.jme3.renderer.queue.GeometryList)
     */
    public void flushQueue(ViewPort vp) {
        renderViewPortQueues(vp, true);
    }

    /**
     * Clears the queue of the given ViewPort.
     * Simply calls {@link RenderQueue#clear() } on the ViewPort's
     * {@link ViewPort#getQueue() render queue}.
     *
     * @param vp The ViewPort of which the queue will be cleared.
     *
     * @see RenderQueue#clear()
     * @see ViewPort#getQueue()
     */
    public void clearQueue(ViewPort vp) {
        vp.getQueue().clear();
    }

    /**
     * Sets the light filter to use when rendering lit Geometries.
     *
     * @see LightFilter
     * @param lightFilter The light filter. Set it to null if you want all lights to be rendered.
     */
    public void setLightFilter(LightFilter lightFilter) {
        this.lightFilter = lightFilter;
    }

    /**
     * Returns the current LightFilter.
     *
     * @return the current light filter
     */
    public LightFilter getLightFilter() {
        return this.lightFilter;
    }

    /**
     * Defines what light mode will be selected when a technique offers several light modes.
     *
     * @param preferredLightMode The light mode to use.
     */
    public void setPreferredLightMode(TechniqueDef.LightMode preferredLightMode) {
        this.preferredLightMode = preferredLightMode;
    }

    /**
     * Returns the preferred light mode.
     *
     * @return the light mode.
     */
    public TechniqueDef.LightMode getPreferredLightMode() {
        return preferredLightMode;
    }

    /**
     * Returns the number of lights used for each pass when the light mode is single pass.
     *
     * <p>
     * This value is automatically scaled up (in powers of two, up to
     * {@link #getMaxSinglePassLightBatchSize()}) during rendering whenever a geometry has more lights than
     * the current batch size.
     *
     * @return the number of lights.
     */
    public int getSinglePassLightBatchSize() {
        return singlePassLightBatchSize;
    }

    /**
     * Sets the number of lights to use for each pass when the light mode is single pass, and simultaneously
     * sets the maximum batch size to the same value.
     *
     * <p>
     * This effectively pins the batch size and disables the automatic scaling, which is useful when you know
     * in advance how many lights your scene uses.
     *
     * <p>
     * To set only the upper limit while still allowing automatic scaling, use
     * {@link #setMaxSinglePassLightBatchSize(int)} instead.
     *
     * @param singlePassLightBatchSize the number of lights (minimum 1).
     */
    public void setSinglePassLightBatchSize(int singlePassLightBatchSize) {
        this.singlePassLightBatchSize = Math.max(singlePassLightBatchSize, 1);
        this.maxSinglePassLightBatchSize = this.singlePassLightBatchSize;
    }

    /**
     * Returns the maximum number of lights allowed in a single pass batch.
     *
     * <p>
     * The batch size will never be auto-scaled beyond this value. 
     *
     * @return the maximum single pass light batch size.
     */
    public int getMaxSinglePassLightBatchSize() {
        return maxSinglePassLightBatchSize;
    }

    /**
     * Sets the maximum number of lights allowed in a single pass batch.
     *
     * <p>
     * The requested value is clamped to a hardware-safe upper bound.
     *
     * <p>
     * If the current {@link #getSinglePassLightBatchSize() batch size} exceeds the new maximum, it is clamped
     * down to the new maximum. Otherwise the current batch size is left unchanged and will continue to
     * auto-scale up to the new limit.
     *
     * @param maxSinglePassLightBatchSize    the maximum number of lights (minimum 1).
     */
    public void setMaxSinglePassLightBatchSize(int maxSinglePassLightBatchSize) {
        this.maxSinglePassLightBatchSize = Math.max(maxSinglePassLightBatchSize, 1);
        // Clamp to a hardware-safe value.
        Integer fragUniformVecs = renderer.getLimits().get(Limits.FragmentUniformVectors);
        if (fragUniformVecs != null && fragUniformVecs > 0) {
            int reservedUniforms = Math.min(Math.max(fragUniformVecs / RESERVED_UNIFORM_FRACTION, 1), RESERVED_UNIFORMS_MAX);
            int maxBatchForHardware = Math.max((fragUniformVecs - reservedUniforms) / VEC4_UNIFORMS_PER_LIGHT, 1);
            if (this.maxSinglePassLightBatchSize > 16 && maxBatchForHardware < 16) {
                logger.log(Level.WARNING,
                        "setMaxSinglePassLightBatchSize({0}) was requested but hardware only supports"
                                + " {1} lights per pass (FragmentUniformVectors={2}); clamping to {1}.",
                        new Object[] { maxSinglePassLightBatchSize, maxBatchForHardware, fragUniformVecs });
            }
            this.maxSinglePassLightBatchSize = Math.min(this.maxSinglePassLightBatchSize, maxBatchForHardware);
        }
        if (singlePassLightBatchSize > this.maxSinglePassLightBatchSize) {
            singlePassLightBatchSize = this.maxSinglePassLightBatchSize;
        }
    }

    /**
     * Renders the given viewport queues.
     *
     * <p>Changes the {@link Renderer#setDepthRange(float, float) depth range}
     * appropriately as expected by each queue and then calls
     * {@link RenderQueue#renderQueue(com.jme3.renderer.queue.RenderQueue.Bucket,
     * com.jme3.renderer.RenderManager, com.jme3.renderer.Camera, boolean) }
     * on the queue. Makes sure to restore the depth range to [0, 1]
     * at the end of the call.
     * Note that the {@link Bucket#Translucent translucent bucket} is NOT
     * rendered by this method. Instead, the user should call
     * {@link #renderTranslucentQueue(com.jme3.renderer.ViewPort) }
     * after this call.
     *
     * @param vp the viewport of which queue should be rendered
     * @param flush If true, the queues will be cleared after
     *     rendering.
     *
     * @see RenderQueue
     * @see #renderTranslucentQueue(com.jme3.renderer.ViewPort)
     */
    public void renderViewPortQueues(ViewPort vp, boolean flush) {
        RenderQueue rq = vp.getQueue();
        Camera cam = vp.getCamera();
        boolean depthRangeChanged = false;

        // render opaque objects with default depth range
        // opaque objects are sorted front-to-back, reducing overdraw
        if (prof != null) {
            prof.vpStep(VpStep.RenderBucket, vp, Bucket.Opaque);
        }
        rq.renderQueue(Bucket.Opaque, this, cam, flush);

        // render the sky, with depth range set to the farthest
        if (!rq.isQueueEmpty(Bucket.Sky)) {
            if (prof != null) {
                prof.vpStep(VpStep.RenderBucket, vp, Bucket.Sky);
            }
            renderer.setDepthRange(1, 1);
            rq.renderQueue(Bucket.Sky, this, cam, flush);
            depthRangeChanged = true;
        }

        // transparent objects are last because they require blending with the
        // rest of the scene's objects. Consequently, they are sorted
        // back-to-front.
        if (!rq.isQueueEmpty(Bucket.Transparent)) {
            if (prof != null) {
                prof.vpStep(VpStep.RenderBucket, vp, Bucket.Transparent);
            }
            if (depthRangeChanged) {
                renderer.setDepthRange(0, 1);
                depthRangeChanged = false;
            }
            rq.renderQueue(Bucket.Transparent, this, cam, flush);
        }

        if (!rq.isQueueEmpty(Bucket.Gui)) {
            if (prof != null) {
                prof.vpStep(VpStep.RenderBucket, vp, Bucket.Gui);
            }
            renderer.setDepthRange(0, 0);
            setViewPortCamera(vp, true);
            rq.renderQueue(Bucket.Gui, this, cam, flush);
            setViewPortCamera(vp, false);
            depthRangeChanged = true;
        }

        // restore range to default
        if (depthRangeChanged) {
            renderer.setDepthRange(0, 1);
        }
    }

    /**
     * Renders the {@link Bucket#Translucent translucent queue} on the viewPort.
     *
     * <p>This call does nothing unless {@link #setHandleTranslucentBucket(boolean) }
     * is set to true. This method clears the translucent queue after rendering
     * it.
     *
     * @param vp The viewport of which the translucent queue should be rendered.
     *
     * @see #renderViewPortQueues(com.jme3.renderer.ViewPort, boolean)
     * @see #setHandleTranslucentBucket(boolean)
     */
    public void renderTranslucentQueue(ViewPort vp) {
        if (prof != null) {
            prof.vpStep(VpStep.RenderBucket, vp, Bucket.Translucent);
        }

        RenderQueue rq = vp.getQueue();
        if (!rq.isQueueEmpty(Bucket.Translucent) && handleTranslucentBucket) {
            rq.renderQueue(Bucket.Translucent, this, vp.getCamera(), true);
        }
    }

    private void setViewPort(Camera cam, int surfaceWidth, int surfaceHeight) {
        int viewX = (int) (cam.getViewPortLeft() * surfaceWidth);
        int viewY = (int) (cam.getViewPortBottom() * surfaceHeight);
        int viewWidth = (int) (cam.getViewPortRight() * surfaceWidth) - viewX;
        int viewHeight = (int) (cam.getViewPortTop() * surfaceHeight) - viewY;

        // Framebuffer binds and pipeline cleanup can reset these even when the camera is unchanged.
        // The renderer caches the actual graphics API state.
        renderer.setViewPort(viewX, viewY, viewWidth, viewHeight);
        renderer.setClipRect(viewX, viewY, viewWidth, viewHeight);
        if (cam != prevCam || cam.isViewportChanged()
                || surfaceWidth != prevViewportWidth || surfaceHeight != prevViewportHeight) {
            uniformBindingManager.setViewPort(viewX, viewY, viewWidth, viewHeight);
            cam.clearViewportChanged();
            prevCam = cam;
            prevViewportWidth = surfaceWidth;
            prevViewportHeight = surfaceHeight;

//            float translateX = viewWidth == viewX ? 0 : -(viewWidth + viewX) / (viewWidth - viewX);
//            float translateY = viewHeight == viewY ? 0 : -(viewHeight + viewY) / (viewHeight - viewY);
//            float scaleX = viewWidth == viewX ? 1f : 2f / (viewWidth - viewX);
//            float scaleY = viewHeight == viewY ? 1f : 2f / (viewHeight - viewY);
//
//            orthoMatrix.loadIdentity();
//            orthoMatrix.setTranslation(translateX, translateY, 0);
//            orthoMatrix.setScale(scaleX, scaleY, 0);

            orthoMatrix.loadIdentity();
            orthoMatrix.setTranslation(-1f, -1f, 0f);
            orthoMatrix.setScale(2f / cam.getWidth(), 2f / cam.getHeight(), 0f);
        }
    }

    private void setViewProjection(Camera cam, boolean ortho) {
        if (ortho) {
            uniformBindingManager.setCamera(cam, Matrix4f.IDENTITY, orthoMatrix, orthoMatrix);
        } else {
            uniformBindingManager.setCamera(cam, cam.getViewMatrix(), cam.getProjectionMatrix(),
                    cam.getViewProjectionMatrix());
        }
    }

    /**
     * Sets the camera to use for rendering.
     *
     * <p>First, the camera's
     * {@link Camera#setViewPort(float, float, float, float) view port parameters}
     * are applied. Then, the camera's {@link Camera#getViewMatrix() view} and
     * {@link Camera#getProjectionMatrix() projection} matrices are set
     * on the renderer. If <code>ortho</code> is <code>true</code>, then
     * instead of using the camera's view and projection matrices, an ortho
     * matrix is computed and used instead of the view projection matrix.
     * The ortho matrix converts from the range (0 ~ Width, 0 ~ Height, -1 ~ +1)
     * to the clip range (-1 ~ +1, -1 ~ +1, -1 ~ +1).
     *
     * @param cam The camera to set
     * @param ortho True if to use orthographic projection (for GUI rendering),
     *     false if to use the camera's view and projection matrices.
     */
    public void setCamera(Camera cam, boolean ortho) {
        setCamera(cam, ortho, cam.getWidth(), cam.getHeight());
    }

    /**
     * Applies the view's camera using its render target's pixel dimensions.
     * Unlike {@link #applyViewPort(ViewPort)}, this does not bind or clear a framebuffer.
     *
     * @param vp the view whose camera and target size to use
     * @param ortho true to use the GUI projection in logical coordinates
     */
    public void setViewPortCamera(ViewPort vp, boolean ortho) {
        setCamera(vp.getCamera(), ortho, vp.getRenderTargetWidth(), vp.getRenderTargetHeight());
    }

    /**
     * Sets the camera while applying its normalized viewport to an explicit
     * render-target size.
     *
     * <p>This overload is intended for rendering paths where camera dimensions
     * are logical coordinates but the framebuffer uses a different physical
     * size, such as HiDPI, supersampling, and post-processing.</p>
     *
     * @param cam the camera to set
     * @param ortho true to use GUI orthographic projection
     * @param targetWidth physical render-target width
     * @param targetHeight physical render-target height
     */
    public void setCamera(Camera cam, boolean ortho, int targetWidth, int targetHeight) {
        // Tell the light filter which camera to use for filtering.
        if (lightFilter != null) {
            lightFilter.setCamera(cam);
        }
        prevOrtho = ortho;
        setViewPort(cam, targetWidth, targetHeight);
        setViewProjection(cam, ortho);
    }

    /**
     * Draws the viewport but without notifying {@link SceneProcessor scene
     * processors} of any rendering events.
     *
     * @param vp The ViewPort to render
     *
     * @see #renderViewPort(com.jme3.renderer.ViewPort, float)
     */
    public void renderViewPortRaw(ViewPort vp) {
        setViewPortCamera(vp, false);
        List<Spatial> scenes = vp.getScenes();
        for (int i = scenes.size() - 1; i >= 0; i--) {
            renderScene(scenes.get(i), vp);
        }
        flushQueue(vp);
    }

    /**
     * Applies the ViewPort's Camera and FrameBuffer in preparation
     * for rendering.
     *
     * @param vp The ViewPort to apply.
     */
    public void applyViewPort(ViewPort vp) {
        renderer.setFrameBuffer(vp.getOutputFrameBuffer());
        setViewPortCamera(vp, false);
        if (vp.isClearDepth() || vp.isClearColor() || vp.isClearStencil()) {
            if (vp.isClearColor()) {
                renderer.setBackgroundColor(vp.getBackgroundColor());
            }
            renderer.clearBuffers(vp.isClearColor(), vp.isClearDepth(), vp.isClearStencil());
        }
    }

    /**
     * Renders the {@link ViewPort} using the ViewPort's {@link RenderPipeline}.
     * <p>
     * If the ViewPort's RenderPipeline is null, the pipeline returned by
     * {@link #getPipeline()} is used instead.
     * <p>
     * If the ViewPort is disabled, no rendering will occur.
     *
     * @param vp View port to render
     * @param tpf Time per frame value
     */
    public void renderViewPort(ViewPort vp, float tpf) {
        if (!vp.isEnabled()) {
            return;
        }
        RenderPipeline<? extends PipelineContext> pipeline = vp.getPipeline();
        if (pipeline == null) {
            pipeline = defaultPipeline;
        }
        renderViewPort(vp, tpf, pipeline);
    }

    private <T extends PipelineContext> void renderViewPort(ViewPort vp, float tpf, RenderPipeline<T> pipeline) {
        T context = pipeline.fetchPipelineContext(this);
        if (context == null) {
            throw new NullPointerException("Failed to fetch pipeline context.");
        }
        if (!context.startViewPortRender(this, vp)) {
            usedContexts.add(context);
        }
        if (!pipeline.hasRenderedThisFrame()) {
            usedPipelines.add(pipeline);
            pipeline.startRenderFrame(this);
        }

        pipeline.pipelineRender(this, context, vp, tpf);
        context.endViewPortRender(this, vp);
    }

    /**
     * Called by the application to render any ViewPorts
     * added to this RenderManager.
     *
     * <p>Renders any viewports that were added using the following methods:
     * <ul>
     * <li>{@link #createPreView(java.lang.String, com.jme3.renderer.Camera) }</li>
     * <li>{@link #createMainView(java.lang.String, com.jme3.renderer.Camera) }</li>
     * <li>{@link #createPostView(java.lang.String, com.jme3.renderer.Camera) }</li>
     * </ul>
     *
     * @param tpf Time per frame value
     * @param mainFrameBufferActive true to render viewports with no output
     *     FrameBuffer, false to skip them
     */
    public void render(float tpf, boolean mainFrameBufferActive) {
        if (renderer instanceof NullRenderer) {
            return;
        }

        uniformBindingManager.newFrame();

        if (prof != null) {
            prof.appStep(AppStep.RenderPreviewViewPorts);
        }
        for (int i = 0; i < preViewPorts.size(); i++) {
            ViewPort vp = preViewPorts.get(i);
            if (vp.getOutputFrameBuffer() != null || mainFrameBufferActive) {
                renderViewPort(vp, tpf);
            }
        }

        if (prof != null) {
            prof.appStep(AppStep.RenderMainViewPorts);
        }
        for (int i = 0; i < viewPorts.size(); i++) {
            ViewPort vp = viewPorts.get(i);
            if (vp.getOutputFrameBuffer() != null || mainFrameBufferActive) {
                renderViewPort(vp, tpf);
            }
        }

        if (prof != null) {
            prof.appStep(AppStep.RenderPostViewPorts);
        }
        for (int i = 0; i < postViewPorts.size(); i++) {
            ViewPort vp = postViewPorts.get(i);
            if (vp.getOutputFrameBuffer() != null || mainFrameBufferActive) {
                renderViewPort(vp, tpf);
            }
        }

        // cleanup for used render pipelines and pipeline contexts only
        for (int i = 0; i < usedContexts.size(); i++) {
            usedContexts.get(i).endContextRenderFrame(this);
        }
        for (RenderPipeline<?> p : usedPipelines) {
            p.endRenderFrame(this);
        }
        usedContexts.clear();
        usedPipelines.clear();
    }

    /**
     * Returns true if the draw buffer target id is passed to the shader.
     *
     * @return True if the draw buffer target id is passed to the shaders.
     */
    public boolean getPassDrawBufferTargetIdToShaders() {
        return forcedOverrides.contains(boundDrawBufferId);
    }

    /**
     * Enable or disable passing the draw buffer target id to the shaders. This
     * is needed to handle FrameBuffer.setTargetIndex correctly in some
     * backends. When enabled, a material parameter named "BoundDrawBuffer" of
     * type Int will be added to forced material parameters.
     *
     * @param enable True to enable, false to disable (default is true)
     */
    public void setPassDrawBufferTargetIdToShaders(boolean enable) {
        if (enable) {
            if (!forcedOverrides.contains(boundDrawBufferId)) {
                forcedOverrides.add(boundDrawBufferId);
            }
        } else {
            forcedOverrides.remove(boundDrawBufferId);
        }
    }

    /**
     * Set a render filter. Every geometry will be tested against this filter
     * before rendering and will only be rendered if the filter returns true.
     * This allows for custom culling or selective rendering based on geometry properties.
     *
     * @param filter The render filter to apply, or null to remove any existing filter.
     */
    public void setRenderFilter(Predicate<Geometry> filter) {
        renderFilter = filter;
    }

    /**
     * Returns the render filter that the RenderManager is currently using.
     *
     * @return The currently active render filter, or null if no filter is set.
     */
    public Predicate<Geometry> getRenderFilter() {
        return renderFilter;
    }

}
