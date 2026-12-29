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

import com.jme3.backend.Engine;
import com.jme3.camera.ViewPortArea;
import com.jme3.image.Texture;
import com.jme3.commands.CommandBuffer;
import com.jme3.formats.Format;
import com.jme3.image.BasicTexture;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;
import com.jme3.material.PipelineKey;
import com.jme3.shader.ShaderModule;
import com.jme3.pipeline.CompareOp;
import com.jme3.pipeline.CullMode;
import com.jme3.pipeline.PipelineLayout;
import com.jme3.pipeline.SpecializationConstants;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.LoadStorePolicy;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.pipeline.graphics.DepthTest;
import com.jme3.pipeline.Pipeline;
import com.jme3.shader.Sampler;
import com.jme3.shader.vars.Sampler2D;
import com.jme3.util.Flag;

import java.awt.Point;
import java.util.*;

/**
 * Filters are 2D effects applied to the rendered scene.<br>
 * The filter is fed with the color and depth textures of the scene given to
 * {@link FilterPostProcessor#render}, or with the output of the previous filter.<br>
 * Its {@link FilterShader shader} draws a triangle covering the target, sampling the scene
 * texture to apply the desired effect.<br>
 * <br>
 * This class is abstract, any Filter must extend it.<br>
 * Any filter holds a frame buffer and a texture it renders to, unless it is the last filter
 * rendered, which renders straight to the output given to the processor.<br>
 * {@link #createShader()} must return the shader implementing the desired effect.<br>
 *
 * @author Rémy Bouquet aka Nehon
 */
public abstract class Filter {

    private String name;
    /** Pass rendering the filter's output. */
    protected Pass defaultPass;
    /** Passes rendered after the default pass. */
    protected final List<Pass> postRenderPasses = new ArrayList<>();
    /** Whether the filter is rendered. */
    protected boolean enabled = true;
    /** Processor the filter belongs to, or null. */
    protected FilterPostProcessor processor;

    /**
     * Creates a filter.
     *
     * @param name name of the filter
     */
    public Filter(String name) {
        this.name = name;
    }

    /**
     * construct a Filter
     */
    protected Filter() {
        this("filter");
    }

    /**
     * Passes are like filters within filters.
     * Some filters will need multiple passes before the final render.
     * <p>
     * A pass draws its {@link FilterShader shader} over a whole target. Its shader is compiled
     * the first time the pass is initialized and kept until the device is destroyed, so a pass
     * can be cleaned up and initialized again, e.g. when the processor is resized.
     */
    public class Pass {

        private final String name;
        private final FilterShader shader;
        private Collection<ShaderModule> stages;
        private final Map<PipelineKey, Pipeline> pipelines = new HashMap<>();
        // targets are few and live long, so pipelines are looked up by target without building a key,
        // unless the shader's specialization changed since the target's pipeline was made
        private final Map<FrameBuffer, TargetPipeline> targetPipelines = new IdentityHashMap<>();
        private PipelineLayout layout;
        private GpuImage renderedImage;
        private FrameBuffer renderFrameBuffer;
        private Texture renderedTexture, renderedTextureBilinear;

        /**
         * Creates a pass.
         *
         * @param name name of the pass, or null
         * @param shader shader drawn by the pass
         */
        public Pass(String name, FilterShader shader) {
            this.name = name;
            this.shader = Objects.requireNonNull(shader);
        }

        /**
         * Creates an unnamed pass.
         *
         * @param shader shader drawn by the pass
         */
        public Pass(FilterShader shader) {
            this(null, shader);
        }

        /**
         * init the pass, called internally: creates the texture this pass renders to, replacing
         * any created before, and compiles the shader if it is not compiled yet. Must be called
         * once the filter is attached to a processor.
         *
         * @param engine engine to create resources with (not null)
         * @param width the width (in pixels, &gt;0)
         * @param height the height (in pixels, &gt;0)
         * @param textureFormat format of the rendered texture
         */
        public void init(Engine engine, int width, int height, Format textureFormat) {
            compile(engine);
            cleanup();
            renderedImage = FilterPostProcessor.createTargetImage(engine, width, height, textureFormat, 1,
                    Flag.of(GpuImage.Role.ColorAttachment, GpuImage.Role.Sampled));
            ImageView view = engine.createImageView(renderedImage);
            renderFrameBuffer = new FrameBuffer(1);
            renderFrameBuffer.setColorTarget(0, RenderTarget.color(view));
            renderedTexture = new BasicTexture(view, processor.getSampler(false));
            renderedTextureBilinear = new BasicTexture(view, processor.getSampler(true));
        }

        /**
         * Initializes a pass that has no texture of its own, and only renders to the targets it
         * is given: compiles the shader if it is not compiled yet. Must be called once the filter
         * is attached to a processor.
         *
         * @param engine engine to create resources with (not null)
         */
        public void init(Engine engine) {
            compile(engine);
        }

        private void compile(Engine engine) {
            if (layout != null) {
                return;
            }
            shader.compile(engine, processor.getFrameCycle(), 1);
            stages = shader.getModules().values();
            layout = engine.createPipelineLayout(shader.getSetLayouts(), shader.getPushConstantRanges());
        }

        /**
         * Tests whether the shader samples the scene texture.
         *
         * @return true if the shader samples the scene texture
         * @throws IllegalStateException if the pass was never initialized
         */
        public boolean requiresSceneAsTexture() {
            return uses(shader.getSceneTexture());
        }

        /**
         * Tests whether the shader samples the depth texture.
         *
         * @return true if the shader samples the depth texture
         * @throws IllegalStateException if the pass was never initialized
         */
        public boolean requiresDepthAsTexture() {
            return uses(shader.getDepthTexture());
        }

        private boolean uses(Sampler<Sampler2D> input) {
            if (layout == null) {
                throw new IllegalStateException("Pass is not initialized.");
            }
            return shader.getBinding(input) >= 0;
        }

        /**
         * Override to change the pipeline state this pass renders with, e.g. to enable blending.
         * By default, culling, depth testing, and blending are disabled. Called once per target,
         * and again whenever the values of the shader's specialization constants change.
         *
         * @param key pipeline state, with the attachments and push constants already set
         */
        protected void configurePipeline(PipelineKey key) {
        }

        /**
         * Override to set the shader's push constants and descriptors before each draw. Called
         * with the pipeline bound, before the descriptors are bound; use this pass as the key of
         * descriptor resources.
         *
         * @param cmd command buffer being recorded
         */
        protected void beforeRender(CommandBuffer cmd) {
        }

        /**
         * Renders this pass to {@code target}. If {@code target} is this pass's own frame buffer,
         * the rendered texture is ready to be sampled afterward.
         *
         * @param cmd command buffer to record into
         * @param target frame buffer to render to, whose rendering is begun and ended here
         * @param area area of {@code target} to render to, or null to cover all of it
         * @param loadStore load and store operations of {@code target}'s attachments
         * @param sceneTexture texture to sample as the scene, if the shader samples one
         * @param depthTexture texture to sample as depth, if the shader samples one
         */
        public void render(CommandBuffer cmd, FrameBuffer target, ViewPortArea area, LoadStorePolicy loadStore,
                           Texture sceneTexture, Texture depthTexture) {
            cmd.cmdBeginFrameBufferDynamic(target, loadStore);
            cmd.cmdBindPipeline(getPipeline(target));
            if (area != null) {
                cmd.cmdSetViewPort(area);
            } else {
                Point size = target.getArea();
                cmd.cmdSetViewport(0, 0, size.x, size.y, 0, 1);
                cmd.cmdSetScissor(0, 0, size.x, size.y);
            }
            setInput(shader.getSceneTexture(), sceneTexture, "scene");
            setInput(shader.getDepthTexture(), depthTexture, "depth");
            beforeRender(cmd);
            shader.bindDescriptors(cmd, this);
            cmd.cmdDraw(3, 1);
            cmd.cmdEndFrameBuffer();
            if (target == renderFrameBuffer) {
                renderedImage.transitionLayout(cmd, GpuImage.Layout.ShaderReadOnlyOptimal);
            }
        }

        private void setInput(Sampler<Sampler2D> input, Texture texture, String what) {
            if (shader.getBinding(input) < 0) {
                return;
            }
            if (texture == null) {
                throw new IllegalStateException(this + " samples the " + what + " texture, but none is available.");
            }
            input.set(this, texture);
        }

        private Pipeline getPipeline(FrameBuffer target) {
            SpecializationConstants specialization = shader.getSpecializationConstants();
            TargetPipeline cached = targetPipelines.get(target);
            if (cached == null || !cached.specialization.equals(specialization)) {
                PipelineKey key = new PipelineKey();
                key.setCullMode(CullMode.None);
                key.setDepthTest(new DepthTest(false, false, CompareOp.Always, false));
                key.setPushConstants(layout.getPushConstantRanges());
                key.setSpecialization(specialization);
                key.setAttachments(target);
                configurePipeline(key);
                cached = new TargetPipeline(specialization,
                        pipelines.computeIfAbsent(key, k -> layout.createGraphicsPipeline(stages, k)));
                targetPipelines.put(target, cached);
            }
            return cached.pipeline;
        }

        /**
         * Returns the shader.
         *
         * @return shader
         */
        public FilterShader getShader() {
            return shader;
        }

        /**
         * Returns the render frame buffer.
         *
         * @return render frame buffer
         */
        public FrameBuffer getRenderFrameBuffer() {
            return renderFrameBuffer;
        }

        /**
         * Returns the rendered texture with nearest filtering.
         *
         * @return texture this pass renders to, sampled with nearest filtering, or null if not initialized
         */
        public Texture getRenderedTexture() {
            return renderedTexture;
        }

        /**
         * Returns the rendered texture.
         *
         * @param bilinear true to sample with bilinear filtering, false for nearest filtering
         * @return texture this pass renders to, or null if not initialized
         */
        public Texture getRenderedTexture(boolean bilinear) {
            return bilinear ? renderedTextureBilinear : renderedTexture;
        }

        /**
         * Destroys the texture this pass renders to. The compiled shader and pipelines are kept,
         * so the pass may be initialized again.
         */
        public void cleanup() {
            if (renderedImage != null) {
                renderedImage.destroy(); // also destroys the view
                renderedImage = null;
            }
            renderFrameBuffer = null;
            renderedTexture = null;
            renderedTextureBilinear = null;
            targetPipelines.clear();
            if (layout != null) {
                shader.releaseDescriptors(this);
            }
        }

        @Override
        public String toString() {
            return name == null ? super.toString() : name;
        }
    }

    /**
     * A pipeline a pass renders to a target with, and the specialization it was made with.
     */
    private static final class TargetPipeline {

        private final SpecializationConstants specialization;
        private final Pipeline pipeline;

        private TargetPipeline(SpecializationConstants specialization, Pipeline pipeline) {
            this.specialization = specialization;
            this.pipeline = pipeline;
        }

    }

    /**
     * Returns the processor's default pass texture format.
     *
     * @return the default pass texture format
     */
    protected Format getDefaultPassTextureFormat() {
        return processor.getDefaultPassTextureFormat();
    }

    /**
     *
     * initialize this filter
     * use InitFilter for overriding filter initialization
     * @param engine the engine to create resources with
     * @param w the width
     * @param h the height
     */
    protected final void init(Engine engine, int w, int h) {
        if (defaultPass == null) {
            defaultPass = new Pass(name, createShader()) {
                @Override
                protected void configurePipeline(PipelineKey key) {
                    Filter.this.configurePipeline(key);
                }
                @Override
                protected void beforeRender(CommandBuffer cmd) {
                    Filter.this.beforeRender(cmd);
                }
            };
        }
        defaultPass.init(engine, w, h, getDefaultPassTextureFormat());
        initFilter(engine, w, h);
    }

    /**
     * cleanup this filter
     */
    protected final void cleanup() {
        if (defaultPass != null) {
            defaultPass.cleanup();
        }
        for (Pass pass : postRenderPasses) {
            pass.cleanup();
        }
        cleanUpFilter();
        processor = null;
    }

    /**
     * Creates the shader of this filter's final pass. Called once, the first time the filter is
     * initialized.
     *
     * @return the shader implementing this filter's effect
     */
    protected abstract FilterShader createShader();

    /**
     * Initialization of filter subclasses.
     * This method is called when the filter is added to an initialized FilterPostProcessor, when
     * the processor is initialized, and whenever it is resized. It should initialize extra
     * passes, and add them to {@link #getPostRenderPasses()} the first time. Filters that need
     * the camera, e.g. for its near and far planes, should be given it directly.
     * @param engine the engine to create resources with
     * @param w the width of the filter
     * @param h the height of the filter
     */
    protected void initFilter(Engine engine, int w, int h) {
    }

    /**
     * override this method if you have some cleanup to do
     */
    protected void cleanUpFilter() {
    }

    /**
     * Override to change the pipeline state this filter's final pass renders with.
     *
     * @param key pipeline state
     * @see Pass#configurePipeline(PipelineKey)
     */
    protected void configurePipeline(PipelineKey key) {
    }

    /**
     * Override to set the push constants and descriptors of {@link #getShader() this filter's
     * shader} before it is drawn. Descriptor resources are keyed by {@link #getDefaultPass()}.
     *
     * @param cmd command buffer being recorded
     * @see Pass#beforeRender(CommandBuffer)
     */
    protected void beforeRender(CommandBuffer cmd) {
    }

    /**
     * Override this method if you want to modify parameters according to tpf before the filters
     * are rendered. Called by {@link FilterPostProcessor#render} for each enabled filter, before
     * any filter is rendered. This is useful for animated filters.
     * @param tpf the time used to render the previous frame
     */
    protected void preFrame(float tpf) {
    }

    /**
     * Override this method if you want to make a pass after the extra passes of this filter
     * and just before its default pass is rendered
     *
     * @param cmd command buffer being recorded, with no frame buffer being rendered to
     * @param prevFilterBuffer the FrameBuffer of the previous filter, or null if this is the
     *                         first filter rendered, which reads the scene textures given to
     *                         the processor
     */
    protected void postFrame(CommandBuffer cmd, FrameBuffer prevFilterBuffer) {
    }

    /**
     * returns the name of the filter
     * @return the Filter's name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the name of the filter
     *
     * @param name the desired name (alias created)
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * returns the default pass, which renders this filter's shader
     * @return the default pass, or null if the filter was never initialized
     */
    protected Pass getDefaultPass() {
        return defaultPass;
    }

    /**
     * returns the shader of the default pass
     * @return the shader, or null if the filter was never initialized
     */
    protected FilterShader getShader() {
        return defaultPass != null ? defaultPass.getShader() : null;
    }

    /**
     * returns the default pass frame buffer
     * @return the pre-existing buffer
     */
    protected FrameBuffer getRenderFrameBuffer() {
        return defaultPass.getRenderFrameBuffer();
    }

    /**
     * returns the rendered texture of this filter
     * @param bilinear true to sample with bilinear filtering, false for nearest filtering
     * @return the pre-existing texture
     */
    protected Texture getRenderedTexture(boolean bilinear) {
        return defaultPass.getRenderedTexture(bilinear);
    }

    /**
     * Returns true if any pass of this filter samples the depth texture. Only valid once the
     * filter is initialized.
     *
     * @return true if your Filter needs the depth texture
     */
    protected boolean isRequiresDepthTexture() {
        if (defaultPass.requiresDepthAsTexture()) {
            return true;
        }
        for (Pass pass : postRenderPasses) {
            if (pass.requiresDepthAsTexture()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Override this method and return true if you want the scene (input) texture
     * to use bilinear filtering or false to use nearest filtering.
     *
     * Typically, filters that perform samples <em>in between</em> pixels
     * should enable bilinear filtering.
     *
     * @return true to use linear filtering, false to use nearest filtering.
     */
    protected boolean isRequiresBilinear() {
        return false;
    }

    /**
     * returns the list of the postRender passes, rendered in order before the default pass
     * @return the pre-existing List
     */
    protected List<Pass> getPostRenderPasses() {
        return postRenderPasses;
    }

    /**
     * Enable or disable this filter
     * @param enabled true to enable
     */
    public void setEnabled(boolean enabled) {
        if (processor != null) {
            processor.setFilterState(this, enabled);
        } else {
            this.enabled = enabled;
        }
    }

    /**
     * returns true if the filter is enabled
     * @return enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * sets a reference to the FilterPostProcessor to which this filter is attached
     *
     * @param proc the desired FPP (alias created)
     */
    protected void setProcessor(FilterPostProcessor proc) {
        processor = proc;
    }

    /**
     * This method is called right after the filter has been rendered to the
     * framebuffer.
     * @param cmd command buffer being recorded, with no frame buffer being rendered to
     * @param buffer the framebuffer on which the filter has been rendered, which is the
     *               output given to the processor if this is the last filter rendered
     */
    protected void postFilter(CommandBuffer cmd, FrameBuffer buffer) {
    }
}
