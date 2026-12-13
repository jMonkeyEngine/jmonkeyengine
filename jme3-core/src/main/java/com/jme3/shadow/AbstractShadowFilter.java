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
package com.jme3.shadow;

import com.jme3.backend.Engine;
import com.jme3.post.Filter;
import com.jme3.post.FilterShader;
import com.jme3.renderer.ViewPort;
import com.jme3.util.destruction.Destructor;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.pipeline.CullMode;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Generic abstract filter that holds common implementations for the different
 * shadow filters
 * <p>
 * The filter renders its {@link #getShadowRenderer() renderer}'s shadow maps for the
 * {@link #setViewPort viewport} the scene was rendered with, with the renderer's
 * {@link AbstractShadowRenderer#setPreShadowTechniques pre shadow techniques}, then computes the
 * shadows over the whole scene from its depth, instead of rendering the receivers again. Every
 * pixel the scene rendered depth for receives shadows, whether or not its node is tagged
 * {@value AbstractShadowRenderer#RECEIVE_TAG}; casters are still the nodes tagged
 * {@value AbstractShadowRenderer#CAST_TAG}.
 *
 * @author Rémy Bouquet aka Nehon
 */
public abstract class AbstractShadowFilter<T extends AbstractShadowRenderer> extends Filter {

    protected final T shadowRenderer;
    protected ViewPort viewPort;
    // the pass rendered this frame, or null if the light's shadows cannot be seen
    private ShadowPass pass;
    private final ShadowFilterShader.Constants constants;

    /**
     * Abstract class constructor
     *
     * @param shadowRenderer the shadowRenderer to use for this Filter
     */
    protected AbstractShadowFilter(T shadowRenderer) {
        super("Post Shadow");
        this.shadowRenderer = shadowRenderer;
        // this is legacy setting for shadows with backface shadows
        this.shadowRenderer.setRenderBackFacesShadows(true);
        ShadowFilterShader.Constants c = new ShadowFilterShader.Constants();
        ByteBuffer data = MemoryUtil.memAlloc(c.size());
        c.bind(new DataBuffer(data));
        Destructor.run(data, () -> MemoryUtil.memFree(data));
        constants = c;
    }

    @Override
    protected FilterShader createShader() {
        return new ShadowFilterShader();
    }

    /**
     * Initializes the shadow renderer, unless it is already initialized.
     */
    @Override
    protected void initFilter(Engine engine, int w, int h) {
        if (!shadowRenderer.isInitialized()) {
            shadowRenderer.initialize(engine, processor.getFrameCycle());
        }
    }

    /**
     * Cleans up the shadow renderer.
     */
    @Override
    protected void cleanUpFilter() {
        shadowRenderer.cleanup();
        pass = null;
    }

    /**
     * Renders the shadow maps for the {@link #setViewPort viewport}, if the light's shadows can
     * be seen.
     *
     * @throws IllegalStateException if no viewport is set
     */
    @Override
    protected void postFrame(CommandBuffer cmd, FrameBuffer prevFilterBuffer) {
        if (viewPort == null) {
            throw new IllegalStateException("The viewport the shadows are rendered for is not set.");
        }
        pass = null;
        if (shadowRenderer.renderShadowMaps(cmd, viewPort)) {
            pass = shadowRenderer.prepareShadowPass(viewPort.getCamera());
            // before the pass's pipeline is looked up, which follows the specialization
            pass.specializeReceivers(getFilterShader().getShadows());
        }
    }

    @Override
    protected void beforeRender(CommandBuffer cmd) {
        ShadowFilterShader shader = getFilterShader();
        if (pass != null) {
            pass.setReceiverDescriptors(shader.getShadows(), getDefaultPass());
            constants.shadowPass.set(pass.getIndex());
            constants.enabled.set(1);
        } else {
            constants.shadowPass.set(0);
            constants.enabled.set(0);
        }
        shader.getConstants().set(cmd, constants.cache().getBytes());
    }

    private ShadowFilterShader getFilterShader() {
        return (ShadowFilterShader) getShader();
    }

    /**
     * Sets the viewport the shadows are rendered for: the one the scene given to the filter's
     * processor was rendered with, whose scene the shadow maps are rendered from, and whose
     * camera saw it.
     *
     * @param viewPort the viewport (alias created)
     */
    public void setViewPort(ViewPort viewPort) {
        this.viewPort = viewPort;
    }

    /**
     * @return the viewport the shadows are rendered for, or null if none is set
     */
    public ViewPort getViewPort() {
        return viewPort;
    }

    /**
     * @return the renderer rendering this filter's shadow maps
     */
    public T getShadowRenderer() {
        return shadowRenderer;
    }

    /**
     * How far the shadows are rendered in the view
     *
     * @return shadowZExtend
     * @see #setShadowZExtend(float zFar)
     */
    public float getShadowZExtend() {
        return shadowRenderer.getShadowZExtend();
    }

    /**
     * Set the distance from the eye where the shadows will be rendered default
     * value is dynamically computed to the shadow casters/receivers union bound
     * zFar, capped to view frustum far value.
     *
     * @param zFar the zFar values that override the computed one
     */
    public void setShadowZExtend(float zFar) {
        shadowRenderer.setShadowZExtend(zFar);
    }

    /**
     * Define the length over which the shadow will fade out when using a
     * shadowZextend
     *
     * @param length the fade length in world units
     */
    public void setShadowZFadeLength(float length) {
        shadowRenderer.setShadowZFadeLength(length);
    }

    /**
     * get the length over which the shadow will fade out when using a
     * shadowZextend
     *
     * @return the fade length in world units
     */
    public float getShadowZFadeLength() {
        return shadowRenderer.getShadowZFadeLength();
    }

    /**
     * returns the shadow intensity
     *
     * @see #setShadowIntensity(float shadowIntensity)
     * @return shadowIntensity
     */
    public float getShadowIntensity() {
        return shadowRenderer.getShadowIntensity();
    }

    /**
     * Set the shadowIntensity, the value should be between 0 and 1, a 0 value
     * gives a bright and invisible shadow, a 1 value gives a pitch black
     * shadow, default is 0.7
     *
     * @param shadowIntensity the darkness of the shadow
     */
    final public void setShadowIntensity(float shadowIntensity) {
        shadowRenderer.setShadowIntensity(shadowIntensity);
    }

    /**
     * returns the edges thickness <br>
     *
     * @see #setEdgesThickness(int edgesThickness)
     * @return edgesThickness
     */
    public int getEdgesThickness() {
        return shadowRenderer.getEdgesThickness();
    }

    /**
     * Sets the shadow edges thickness. Default is 10. Setting it to lower values
     * can help reduce the jagged effect of shadow edges.
     *
     * @param edgesThickness the desired thickness (in tenths of a pixel, default=10)
     */
    public void setEdgesThickness(int edgesThickness) {
        shadowRenderer.setEdgesThickness(edgesThickness);
    }

    /**
     * sets the shadow compare mode see {@link CompareMode} for more info
     *
     * @param compareMode the desired mode
     */
    final public void setShadowCompareMode(CompareMode compareMode) {
        shadowRenderer.setShadowCompareMode(compareMode);
    }

    /**
     * returns the shadow compare mode
     *
     * @see CompareMode
     * @return the shadowCompareMode
     */
    public CompareMode getShadowCompareMode() {
        return shadowRenderer.getShadowCompareMode();
    }

    /**
     * Sets the filtering mode for shadow edges see {@link EdgeFilteringMode}
     * for more info
     *
     * @param filterMode the desired mode
     */
    final public void setEdgeFilteringMode(EdgeFilteringMode filterMode) {
        shadowRenderer.setEdgeFilteringMode(filterMode);
    }

    /**
     *
     * !! WARNING !! this parameter is defaulted to true for the ShadowFilter.
     * Setting it to true, may produce edges artifacts on shadows.
     *
     * Set to true if you want back faces shadows on geometries.
     * Note that back faces shadows will be blended over dark lighten areas and may produce overly dark lighting.
     *
     * The filter has no normals, so it tells the faces turned away from the light by how the
     * scene's depth changes across the screen, which is less precise at the edges of faces.
     * This also will automatically adjust the cull mode and the depth bias of the pre shadow pass.
     * You can modify them by using {@link #setPreShadowCullMode(CullMode)} and
     * {@link #setPreShadowDepthBias(float, float)}
     *
     * @param renderBackFacesShadows true or false.
     */
    public void setRenderBackFacesShadows(boolean renderBackFacesShadows) {
        shadowRenderer.setRenderBackFacesShadows(renderBackFacesShadows);
    }

    /**
     * if this filter renders back faces shadows
     * @return true if this filter renders back faces shadows
     */
    public boolean isRenderBackFacesShadows() {
        return shadowRenderer.isRenderBackFacesShadows();
    }

    /**
     * Sets the faces of the casters culled when rendering the shadow maps.
     *
     * @param cullMode the cull mode of the pre shadow pass (not null)
     * @see AbstractShadowRenderer#setPreShadowCullMode(CullMode)
     */
    public void setPreShadowCullMode(CullMode cullMode) {
        shadowRenderer.setPreShadowCullMode(cullMode);
    }

    /**
     * @return the faces of the casters culled when rendering the shadow maps
     */
    public CullMode getPreShadowCullMode() {
        return shadowRenderer.getPreShadowCullMode();
    }

    /**
     * Sets the depth bias of the casters rendered to the shadow maps.
     *
     * @param slopeFactor factor of each polygon's depth slope
     * @param constantFactor constant offset, in units of the smallest resolvable depth difference
     * @see AbstractShadowRenderer#setPreShadowDepthBias(float, float)
     */
    public void setPreShadowDepthBias(float slopeFactor, float constantFactor) {
        shadowRenderer.setPreShadowDepthBias(slopeFactor, constantFactor);
    }

    /**
     * returns the edge filtering mode
     *
     * @see EdgeFilteringMode
     * @return the enum value
     */
    public EdgeFilteringMode getEdgeFilteringMode() {
        return shadowRenderer.getEdgeFilteringMode();
    }

    /**
     * Read the number of shadow maps rendered by this filter.
     *
     * @return count
     */
    public int getNumShadowMaps() {
        return shadowRenderer.getNumShadowMaps();
    }

    /**
     * Read the size of each shadow map rendered by this filter.
     *
     * @return a map's height (which is also its width, in pixels)
     */
    public int getShadowMapSize() {
        return shadowRenderer.getShadowMapSize();
    }
}
