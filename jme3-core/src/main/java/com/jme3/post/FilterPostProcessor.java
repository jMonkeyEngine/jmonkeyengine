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
package com.jme3.post;

import com.jme3.app.DetailedProfiler;
import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPortArea;
import com.jme3.texture.Texture;
import com.jme3.util.collections.SafeArrayList;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.FilterMode;
import com.jme3.vulkan.images.newimage.*;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.LoadStorePolicy;
import com.jme3.vulkan.shadergen.EntryPoint;
import com.jme3.vulkan.shadergen.In;
import com.jme3.vulkan.shadergen.Out;
import com.jme3.vulkan.shadergen.vars.Vec2;
import com.jme3.vulkan.shadergen.vars.Vec4;
import com.jme3.vulkan.util.Flag;

import java.util.*;

/**
 *
 * @author Rémy Bouquet aka Nehon
 */
public class FilterPostProcessor {

    public static final String FPP = FilterPostProcessor.class.getSimpleName();

    // filters cover their whole target, so intermediate targets need not be loaded
    private static final LoadStorePolicy PASS_LOAD_STORE = new LoadStorePolicy(
            EngineImage.Load.DontCare, EngineImage.Load.DontCare, EngineImage.Store.Store, EngineImage.Store.DontCare);
    // the output may hold more than the filtered area, so it is loaded
    private static final LoadStorePolicy OUTPUT_LOAD_STORE = new LoadStorePolicy(
            EngineImage.Load.Load, EngineImage.Load.Load, EngineImage.Store.Store, EngineImage.Store.Store);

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
    private DetailedProfiler prof;

    private Format fbFormat = Format.RGBA16_SFloat;

    /**
     * Create a FilterProcessor
     */
    public FilterPostProcessor() {
    }

    /**
     * Adds a filter to the filters list<br>
     * @param filter the filter to add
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
     * removes this filters from the filters list
     *
     * @param filter the Filter to remove (not null)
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
     * @return the cycle of frames in flight, or null if this processor is not initialized
     */
    public FrameCycle getFrameCycle() {
        return frames;
    }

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
     * init the given filter
     * @param filter
     */
    private void initFilter(Filter filter) {
        filter.setProcessor(this);
        filter.init(engine, width, height);
    }

    static EngineImage createTargetImage(Engine engine, int width, int height, Format format, int samples, Flag<EngineImage.Role> roles) {
        return engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setSize(width, height, 1)
                .setFormat(format)
                .setSamples(samples)
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(roles));
    }

    /**
     * @return true if {@link #initialize(Engine, FrameCycle, int, int)} has been called and
     * {@link #cleanup()} has not since
     */
    public boolean isInitialized() {
        return engine != null;
    }

    /**
     * iterate through the filter list and renders filters
     * @param cmd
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
            if (filter.isEnabled()) {
                startProfiling(filter.getName());
                Texture input = filter.isRequiresBilinear() ? texBilinear : tex;
                for (Filter.Pass pass : filter.getPostRenderPasses()) {
                    startProfiling(pass.toString());
                    pass.render(cmd, pass.getRenderFrameBuffer(), null, PASS_LOAD_STORE, input, depth);
                    endProfiling();
                }
                filter.postFrame(cmd, buff);

                if (i == lastFilterIndex) {
                    filter.getDefaultPass().render(cmd, output, area, OUTPUT_LOAD_STORE, input, depth);
                    buff = output;
                } else {
                    buff = filter.getRenderFrameBuffer();
                    filter.getDefaultPass().render(cmd, buff, null, PASS_LOAD_STORE, input, depth);
                    tex = filter.getRenderedTexture(false);
                    texBilinear = filter.getRenderedTexture(true);
                }
                filter.postFilter(cmd, buff);
                endProfiling();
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
     * transitioned to {@link EngineImage.Layout#ShaderReadOnlyOptimal} here, so the scene must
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
        startProfiling(FPP);
        for (Filter filter : filters.getArray()) {
            if (filter.isEnabled()) {
                filter.preFrame(tpf);
            }
        }
        setSceneView(color.getView());
        color.getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
        if (lastFilterIndex == -1) {
            copyPass.render(cmd, output, area, OUTPUT_LOAD_STORE, sceneTexture, null);
        } else {
            if (depth != null) {
                depth.getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
            }
            renderFilterChain(cmd, depth, output, area);
        }
        endProfiling();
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

    private void startProfiling(String section) {
        if (prof != null) {
            prof.start(section);
        }
    }

    private void endProfiling() {
        if (prof != null) {
            prof.end();
        }
    }

    /**
     * sets the filter to enabled or disabled
     *
     * @param filter the Filter to modify (not null)
     * @param enabled true to enable, false to disable
     */
    protected void setFilterState(Filter filter, boolean enabled) {
        if (filters.contains(filter)) {
            filter.enabled = enabled;
            updateLastFilterIndex();
        }
    }

    /**
     * compute the index of the last filter to render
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

    public void setProfiler(DetailedProfiler profiler) {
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
        updateLastFilterIndex();
    }

    /**
     * @return width of the scene textures this processor filters, in pixels
     */
    public int getWidth() {
        return width;
    }

    /**
     * @return height of the scene textures this processor filters, in pixels
     */
    public int getHeight() {
        return height;
    }

    /**
     *
     * Removes all the filters from this processor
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
     * returns the first filter in the list assignable from the given type
     *
     * @param <T> the filter type
     * @param filterType the filter type
     * @return a filter assignable from the given type
     */
    @SuppressWarnings("unchecked")
    public <T extends Filter> T getFilter(Class<T> filterType) {
        for (Filter c : filters.getArray()) {
            if (filterType.isAssignableFrom(c.getClass())) {
                return (T) c;
            }
        }
        return null;
    }

    /**
     * returns an unmodifiable version of the filter list.
     * @return the filters list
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
