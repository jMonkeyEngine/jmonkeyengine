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
package com.jme3.post;

import com.jme3.backend.Engine;
import com.jme3.backend.FrameCycle;
import com.jme3.commands.CommandBuffer;
import com.jme3.formats.Format;
import com.jme3.image.*;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.LoadStorePolicy;
import com.jme3.profile.AppProfiler;
import com.jme3.profile.SpStep;
import com.jme3.camera.ViewPortArea;
import com.jme3.shader.EntryPoint;
import com.jme3.shader.In;
import com.jme3.shader.Out;
import com.jme3.shader.ShaderStage;
import com.jme3.shader.vars.Vec2;
import com.jme3.shader.vars.Vec4;
import com.jme3.util.Flag;
import com.jme3.util.collections.SafeArrayList;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * A `FilterPostProcessor` applies several {@link Filter}s to a rendered scene. It manages a
 * list of filters that will be applied in the order in which they have been added. The scene
 * is rendered to textures by the caller, then each enabled filter is rendered sequentially,
 * the last one rendering to the output given to {@link #render(CommandBuffer, Texture, Texture,
 * FrameBuffer, ViewPortArea, float) render}.
 *
 * @author Nehon
 */
public class FilterPostProcessor {

    /**
     * The simple name of this class, used for profiling.
     */
    public static final String FPP = FilterPostProcessor.class.getSimpleName();

    // filters cover their whole target, so intermediate targets need not be loaded
    private static final LoadStorePolicy PASS_LOAD_STORE = new LoadStorePolicy(
            GpuImage.Load.DontCare, GpuImage.Load.DontCare, GpuImage.Store.Store, GpuImage.Store.DontCare);
    // the output may hold more than the filtered area, so it is loaded
    private static final LoadStorePolicy OUTPUT_LOAD_STORE = new LoadStorePolicy(
            GpuImage.Load.Load, GpuImage.Load.Load, GpuImage.Store.Store, GpuImage.Store.Store);

    private Engine engine;
    private FrameCycle frames;
    // copies the scene to the output while no filter is enabled
    private final CopyFilter copyFilter = new CopyFilter();
    private Filter.Pass copyPass;
    private Sampler nearestSampler, bilinearSampler;
    // the scene color's view paired with each sampler, kept while the same view is given
    private ImageView sceneView;
    private Texture sceneTexture, sceneTextureBilinear;
    private final SafeArrayList<Filter> filters = new SafeArrayList<>(Filter.class);
    private int width;
    private int height;
    private int lastFilterIndex = -1;
    private AppProfiler prof;

    private Format fbFormat = Format.RGBA16_SFloat;

    /**
     * Creates a new `FilterPostProcessor`.
     */
    public FilterPostProcessor() {
    }

    /**
     * Adds a filter to the list of filters to be applied. Filters are applied
     * in the order they are added. If the processor is already initialized,
     * the filter is immediately initialized as well.
     *
     * @param filter The filter to add (not null).
     * @throws IllegalArgumentException If the provided filter is null.
     */
    public void addFilter(Filter filter) {
        if (filter == null) {
            throw new IllegalArgumentException("Filter cannot be null.");
        }
        filters.add(filter);

        if (isInitialized()) {
            initFilter(filter);
        }

        setFilterState(filter, filter.isEnabled());
    }

    /**
     * Removes a specific filter from the list. The filter's `cleanup` method
     * is called upon removal.
     *
     * @param filter The filter to remove (not null).
     * @throws IllegalArgumentException If the provided filter is null.
     */
    public void removeFilter(Filter filter) {
        if (filter == null) {
            throw new IllegalArgumentException("Filter cannot be null.");
        }
        if (filters.remove(filter)) {
            filter.cleanup();
            updateLastFilterIndex();
        }
    }

    /**
     * Returns an iterator over the filters currently managed by this processor.
     *
     * @return An `Iterator` of {@link Filter} objects.
     */
    public Iterator<Filter> getFilterIterator() {
        return filters.iterator();
    }

    /**
     * Initializes this processor, and every filter added so far, to filter scenes of
     * {@code width} by {@code height} pixels.
     *
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight, which filters keep per-frame resources for
     * @param width width of the scene textures, in pixels
     * @param height height of the scene textures, in pixels
     * @throws IllegalStateException if this processor is already initialized
     */
    public void initialize(Engine engine, FrameCycle frames, int width, int height) {
        if (isInitialized()) {
            throw new IllegalStateException("Processor is already initialized.");
        }
        this.engine = engine;
        this.frames = frames;
        nearestSampler = engine.createSampler(new SamplerInfo()
                .setMinFilter(FilterMode.Nearest)
                .setMagFilter(FilterMode.Nearest));
        bilinearSampler = engine.createSampler(new SamplerInfo()
                .setMinFilter(FilterMode.Linear)
                .setMagFilter(FilterMode.Linear));
        copyFilter.setProcessor(this);
        if (copyPass == null) {
            copyPass = copyFilter.new Pass("Copy", new CopyShader());
        }
        copyPass.init(engine);
        reshape(width, height);
    }

    /**
     * Returns the cycle of frames in flight.
     *
     * @return the cycle of frames in flight, or null if this processor is not initialized
     */
    public FrameCycle getFrameCycle() {
        return frames;
    }

    /**
     * Returns the default color format used for the internal rendering passes of the filters.
     *
     * @return The default `Format` for the filter pass textures.
     */
    public Format getDefaultPassTextureFormat() {
        return fbFormat;
    }

    /**
     * Gets a sampler for filter textures, which clamps to the edge and does not use mipmaps.
     *
     * @param bilinear true for bilinear filtering, false for nearest filtering
     * @return sampler, or null if this processor is not initialized
     */
    public Sampler getSampler(boolean bilinear) {
        return bilinear ? bilinearSampler : nearestSampler;
    }

    /**
     * Initializes a single filter. This method is called when a filter is added
     * or when the post-processor is initialized/reshaped. It sets the processor
     * for the filter and calls the filter's `init` method.
     *
     * @param filter The {@link Filter} to initialize.
     */
    private void initFilter(Filter filter) {
        filter.setProcessor(this);
        filter.init(engine, width, height);
    }

    static GpuImage createTargetImage(Engine engine, int width, int height, Format format, int samples, Flag<GpuImage.Role> roles) {
        return engine.createImage(new ImageInfo(GpuImage.Type.TwoDimensional)
                .setSize(width, height, 1)
                .setFormat(format)
                .setSamples(samples)
                .setTiling(GpuImage.Tiling.Optimal)
                .setRoles(roles));
    }

    /**
     * Tests whether the processor is initialized.
     *
     * @return true if {@link #initialize(Engine, FrameCycle, int, int)} has been called and
     * {@link #cleanup()} has not since
     */
    public boolean isInitialized() {
        return engine != null;
    }

    /**
     * Renders the chain of filters. This method is the core of the post-processing.
     * It iterates through each enabled filter, rendering its extra passes, then its
     * main pass, either to an intermediate target or, for the last filter, to the output.
     *
     * @param cmd command buffer to record into
     * @param depth depth texture of the scene, or null
     * @param output frame buffer the last filter renders to
     * @param area area of the output the last filter renders to, or null for all of it
     */
    private void renderFilterChain(CommandBuffer cmd, Texture depth, FrameBuffer output, ViewPortArea area) {
        Texture tex = sceneTexture;
        Texture texBilinear = sceneTextureBilinear;
        FrameBuffer buff = null;
        for (int i = 0; i < filters.size(); i++) {
            Filter filter = filters.get(i);
            if (prof != null) {
                prof.spStep(SpStep.ProcPostFrame, FPP, filter.getName());
            }

            if (filter.isEnabled()) {
                Texture input = filter.isRequiresBilinear() ? texBilinear : tex;
                // Handle additional passes a filter might have (e.g., blur passes)
                for (Filter.Pass pass : filter.getPostRenderPasses()) {
                    if (prof != null) {
                        prof.spStep(SpStep.ProcPostFrame, FPP, filter.getName(), pass.toString());
                    }
                    pass.render(cmd, pass.getRenderFrameBuffer(), null, PASS_LOAD_STORE, input, depth);
                }
                if (prof != null) {
                    prof.spStep(SpStep.ProcPostFrame, FPP, filter.getName(), "postFrame");
                }
                filter.postFrame(cmd, buff);

                if (prof != null) {
                    prof.spStep(SpStep.ProcPostFrame, FPP, filter.getName(), "render");
                }
                // Render the main pass, to the output if this is the last filter
                if (i == lastFilterIndex) {
                    filter.getDefaultPass().render(cmd, output, area, OUTPUT_LOAD_STORE, input, depth);
                    buff = output;
                } else {
                    buff = filter.getRenderFrameBuffer();
                    filter.getDefaultPass().render(cmd, buff, null, PASS_LOAD_STORE, input, depth);
                    tex = filter.getRenderedTexture(false);
                    texBilinear = filter.getRenderedTexture(true);
                }
                if (prof != null) {
                    prof.spStep(SpStep.ProcPostFrame, FPP, filter.getName(), "postFilter");
                }
                // Call filter's postFilter for final adjustments
                filter.postFilter(cmd, buff);
            }
        }
    }

    /**
     * Filters a scene into {@code output}. Each enabled filter is first
     * {@link Filter#preFrame(float) updated}, then the filters are rendered one after another,
     * the first reading {@code color} and {@code depth}, and the last rendering to
     * {@code output}. If no filter is enabled, {@code color} is copied to {@code output}
     * unchanged.
     * <p>
     * Must be recorded with no frame buffer being rendered to. The scene textures' images are
     * transitioned to {@link GpuImage.Layout#ShaderReadOnlyOptimal} here, so the scene must
     * have been rendered to them, and rendering to them ended, before this is recorded. Filters
     * sample {@code color}'s view with the processor's own {@link #getSampler(boolean) samplers},
     * and {@code depth} with its own sampler.
     *
     * @param cmd command buffer to record into
     * @param color color texture of the scene, single-sampled
     * @param depth depth texture of the scene, viewing only the depth aspect, or null if no
     *              filter reads depth
     * @param output frame buffer to render the filtered scene to
     * @param area area of {@code output} to render to, or null to cover all of it; the
     *             output's contents outside it are kept
     * @param tpf time per frame, passed to the filters
     * @throws IllegalStateException if this processor is not initialized, or a filter reads
     *                               depth and {@code depth} is null
     */
    public void render(CommandBuffer cmd, Texture color, Texture depth, FrameBuffer output,
                       ViewPortArea area, float tpf) {
        if (!isInitialized()) {
            throw new IllegalStateException("Processor is not initialized.");
        }
        // Call preFrame on all enabled filters
        for (Filter filter : filters.getArray()) {
            if (filter.isEnabled()) {
                if (prof != null) {
                    prof.spStep(SpStep.ProcPreFrame, FPP, filter.getName());
                }
                filter.preFrame(tpf);
            }
        }
        setSceneView(color.getView());
        color.getImage().transitionLayout(cmd, GpuImage.Layout.ShaderReadOnlyOptimal);
        if (lastFilterIndex == -1) {
            copyPass.render(cmd, output, area, OUTPUT_LOAD_STORE, sceneTexture, null);
        } else {
            if (depth != null) {
                depth.getImage().transitionLayout(cmd, GpuImage.Layout.ShaderReadOnlyOptimal);
            }
            renderFilterChain(cmd, depth, output, area);
        }
    }

    /**
     * Pairs {@code view} with the processor's samplers, unless it was already.
     */
    private void setSceneView(ImageView view) {
        if (view != sceneView) {
            sceneView = view;
            sceneTexture = new BasicTexture(view, nearestSampler);
            sceneTextureBilinear = new BasicTexture(view, bilinearSampler);
        }
    }

    /**
     * Sets the enabled state of a specific filter. If the filter is part of
     * this processor's list, its `enabled` flag is updated, and the
     * `lastFilterIndex` is recomputed.
     *
     * @param filter The {@link Filter} to modify (not null).
     * @param enabled True to enable the filter, false to disable it.
     */
    protected void setFilterState(Filter filter, boolean enabled) {
        if (filters.contains(filter)) {
            filter.enabled = enabled;
            updateLastFilterIndex();
        }
    }

    /**
     * Computes the index of the last enabled filter in the list. This is used
     * to determine which filter should render to the final output
     * and which should render to intermediate targets. If no filters are
     * enabled, the scene is copied to the output unchanged.
     */
    private void updateLastFilterIndex() {
        lastFilterIndex = -1;
        for (int i = filters.size() - 1; i >= 0; i--) {
            if (filters.get(i).isEnabled()) {
                lastFilterIndex = i;
                return;
            }
        }
    }

    /**
     * Destroys this processor's resources and those of its filters. The processor may be
     * initialized again.
     */
    public void cleanup() {
        if (isInitialized()) {
            for (Filter filter : filters.getArray()) {
                filter.cleanup();
            }
            // keeps the compiled shader, like a filter's passes
            copyPass.cleanup();
            sceneView = null;
            sceneTexture = sceneTextureBilinear = null;
            nearestSampler.destroy();
            bilinearSampler.destroy();
            nearestSampler = null;
            bilinearSampler = null;
            engine = null;
            frames = null;
        }
    }

    /**
     * Sets the profiler instance for this processor.
     *
     * @param profiler The `AppProfiler` instance to use for performance monitoring, or null for none.
     */
    public void setProfiler(AppProfiler profiler) {
        this.prof = profiler;
    }

    /**
     * Recreates the filters' targets at a new size, e.g. after the scene textures are resized.
     *
     * @param w new width of the scene textures (in pixels)
     * @param h new height of the scene textures (in pixels)
     * @throws IllegalStateException if this processor is not initialized
     */
    public void reshape(int w, int h) {
        if (!isInitialized()) {
            throw new IllegalStateException("Processor is not initialized.");
        }
        width = Math.max(1, w);
        height = Math.max(1, h);
        for (Filter filter : filters.getArray()) {
            initFilter(filter);
        }
        // Flags may change before filters receive their processor during init.
        updateLastFilterIndex();
    }

    /**
     * Returns the width of the scene textures.
     *
     * @return width of the scene textures this processor filters, in pixels
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the height of the scene textures.
     *
     * @return height of the scene textures this processor filters, in pixels
     */
    public int getHeight() {
        return height;
    }

    /**
     * Removes all filters currently added to this processor. Each filter's
     * `cleanup` method is called upon removal.
     */
    public void removeAllFilters() {
        for (Filter filter : filters.getArray()) {
            filter.cleanup();
        }
        filters.clear();
        updateLastFilterIndex();
    }

    /**
     * Sets the format of the textures filters render to before the last filter. Takes effect
     * on the next {@link #reshape(int, int) reshape}.
     *
     * @param fbFormat the format
     */
    public void setFrameBufferFormat(Format fbFormat) {
        this.fbFormat = fbFormat;
    }

    /**
     * Returns the first filter in the managed list that is assignable from the
     * given filter type. Useful for retrieving specific filters to modify their properties.
     *
     * @param <T> The type of the filter to retrieve.
     * @param filterType The `Class` object representing the filter type.
     * @return A filter instance assignable from `filterType`, or null if no such filter is found.
     */
    @SuppressWarnings("unchecked")
    public <T extends Filter> T getFilter(Class<T> filterType) {
        for (Filter f : filters.getArray()) {
            if (filterType.isAssignableFrom(f.getClass())) {
                return (T) f;
            }
        }
        return null;
    }

    /**
     * Returns an unmodifiable version of the list of filters currently
     * managed by this processor.
     *
     * @return An unmodifiable `List` of {@link Filter} objects.
     */
    public List<Filter> getFilterList(){
        return Collections.unmodifiableList(filters);
    }

    /**
     * Hosts the pass that copies the scene to the output while no filter is enabled. The
     * filter itself is never initialized or rendered.
     */
    private static final class CopyFilter extends Filter {

        CopyFilter() {
            super("Copy");
        }

        @Override
        protected FilterShader createShader() {
            return new CopyShader();
        }

    }

    /**
     * Outputs the scene texture unchanged.
     */
    private static final class CopyShader extends FilterShader {

        CopyShader() {
            super("FilterCopy");
        }

        @EntryPoint(stage = ShaderStage.Fragment)
        public void fragment(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
            fragColor.set(getSceneTexture().use().sample(texCoord));
        }

    }
}
