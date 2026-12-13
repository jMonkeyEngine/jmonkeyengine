/*
 * Copyright (c) 2009-2024 jMonkeyEngine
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

import com.jme3.math.ColorRGBA;
import com.jme3.texture.GlImage;
import com.jme3.util.collections.IntMap;
import com.jme3.vulkan.StencilOp;
import com.jme3.vulkan.buffer.EngineBuffer;
import com.jme3.vulkan.mesh.InputRate;
import com.jme3.vulkan.pipeline.BlendFactor;
import com.jme3.vulkan.pipeline.BlendOp;
import com.jme3.vulkan.pipeline.CompareOp;
import com.jme3.vulkan.pipeline.CullMode;
import com.jme3.vulkan.pipeline.Topology;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.graphics.ColorBlendAttachment;
import com.jme3.vulkan.shadergen.Shader;

import java.lang.ref.WeakReference;

/**
 * Represents the current state of the graphics library. This class is used
 * internally to reduce state changes. NOTE: This class is specific to OpenGL.
 */
@Deprecated
public class RenderContext {
    /**
     * Number of texture units that JME supports.
     */
    public static final int maxTextureUnits = 16;

    /**
     * Number of buffer object units that JME supports.
     */
    public static final int maxBufferObjectUnits = 8;

    /**
     * Criteria for culling faces.
     */
    public CullMode cullMode;

    /**
     * Enables depth testing for color pixels.
     */
    public boolean depthTestEnabled;

    /**
     * Enables depth writing.
     */
    public boolean depthWriteEnabled;

    /**
     * Enables color writing.
     */
    public boolean colorWriteEnabled;

    /**
     * Enables the clipping rectangle.
     */
    public boolean clipRectEnabled;

    /**
     * Enables z-order offset for polygons.
     */
    public boolean polyOffsetEnabled;

    /**
     * Maximum Z slope for z-order offset.
     */
    public float polyOffsetFactor;

    /**
     * Minimum resolvable depth buffer value for z-order offset.
     */
    public float polyOffsetUnits;

    /**
     * No longer used.
     */
    public float pointSize;

    /**
     * Line width for meshes.
     */
    public float lineWidth;

    public Topology meshMode;

    /**
     * How to blend input pixels with those already in the color buffer.
     */
    public ColorBlendAttachment.Mode blendMode;

    /**
     * RGB blend equation for BlendMode.Custom.
     */
    public BlendOp blendEquation;

    /**
     * Alpha blend equation for BlendMode.Custom.
     */
    public BlendOp blendEquationAlpha;

    /**
     * RGB source blend factor for BlendMode.Custom.
     */
    public BlendFactor sfactorRGB;

    /**
     * RGB destination blend factor for BlendMode.Custom.
     */
    public BlendFactor dfactorRGB;

    /**
     * Alpha source blend factor for BlendMode.Custom.
     */
    public BlendFactor sfactorAlpha;

    /**
     * Alpha destination blend factor for BlendMode.Custom.
     */
    public BlendFactor dfactorAlpha;

    /**
     * Enables wireframe rendering of triangle meshes.
     */
    public boolean wireframe;

    /**
     * ID of the shader for rendering.
     */
    public int boundShaderProgram;

    /**
     * Shader for rendering.
     */
    public Shader boundShader;

    /**
     * ID of the bound FrameBuffer.
     */
    public int boundFBO;

    /**
     * Currently bound FrameBuffer.
     */
    public FrameBuffer boundFB;

    /**
     * Currently bound Renderbuffer.
     */
    public int boundRB;

    public int boundVertexArray;

    /**
     * Currently bound pixel pack pixel buffer.
     */
    public int boundPixelPackPBO;

    /**
     * No longer used.
     */
    public int numTexturesSet;

    /**
     * Current bound texture IDs for each texture unit.
     */
    @SuppressWarnings("unchecked")
    public final WeakReference<GlImage>[] boundTextures = new WeakReference[maxTextureUnits];

    @SuppressWarnings("unchecked")
    public final WeakReference<EngineBuffer>[] boundBO = new WeakReference[maxBufferObjectUnits];

    /**
     * IDList for texture units.
     */
    public final IDList textureIndexList = new IDList();

    /**
     * Currently bound texture unit.
     */
    public int boundTextureUnit;

    /**
     * Stencil Buffer state.
     */
    public boolean stencilTest;
    /**
     * Action taken when the stencil test fails on a front-facing polygon.
     */
    public StencilOp frontStencilStencilFailOperation;
    /**
     * Action taken when the stencil test passes but the depth test fails on a front-facing polygon.
     */
    public StencilOp frontStencilDepthFailOperation;
    /**
     * Action taken when both tests pass on a front-facing polygon.
     */
    public StencilOp frontStencilDepthPassOperation;
    /**
     * Action taken when the stencil test fails on a back-facing polygon.
     */
    public StencilOp backStencilStencilFailOperation;
    /**
     * Action taken when the stencil test passes but the depth test fails on a back-facing polygon.
     */
    public StencilOp backStencilDepthFailOperation;
    /**
     * Action taken when both tests pass on a back-facing polygon.
     */
    public StencilOp backStencilDepthPassOperation;
    /**
     * Stencil test function for front-facing polygons.
     */
    public CompareOp frontStencilFunction;
    /**
     * Stencil test function for back-facing polygons.
     */
    public CompareOp backStencilFunction;

    /**
     * Vertex attribs currently bound and enabled. If a slot is null, then
     * it is disabled.
     */
    @SuppressWarnings("unchecked")
    public final WeakReference<EngineBuffer>[] boundAttribs = new WeakReference[16];

    /**
     * Stores the input rate of each bound attribute, or null if no attribute
     * is bound there. This array mirrors {@link #boundAttribs}.
     */
    public final InputRate[] boundAttribRate = new InputRate[16];

    /**
     * IDList for vertex attributes.
     */
    public final IDList attribIndexList = new IDList();

    /**
     * Depth test function.
     */
    public CompareOp depthFunc;

    /**
     * Alpha test function.
     */
    public CompareOp alphaFunc;

    /**
     * ID of the initial draw buffer.
     */
    public int initialDrawBuf;
    /**
     * ID of the initial read buffer.
     */
    public int initialReadBuf;

    /**
     * Color applied when a color buffer is cleared.
     */
    public ColorRGBA clearColor = new ColorRGBA(0, 0, 0, 0);




    public final IntMap<Integer> boundBuffers = new IntMap<>();




    /**
     * Instantiates a context with appropriate default values.
     */
    public RenderContext() {
        init();
    }


    private void init() {
        cullMode = CullMode.None;
        depthTestEnabled = false;
        depthWriteEnabled = true;
        colorWriteEnabled = true;
        clipRectEnabled = false;
        polyOffsetEnabled = false;
        polyOffsetFactor = 0;
        polyOffsetUnits = 0;
        pointSize = 1;
        lineWidth = 1;
        blendMode = ColorBlendAttachment.Mode.Off;
        blendEquation = BlendOp.Add;
        blendEquationAlpha = BlendOp.Add;
        sfactorRGB = BlendFactor.One;
        dfactorRGB = BlendFactor.One;
        sfactorAlpha = BlendFactor.One;
        dfactorAlpha = BlendFactor.One;
        wireframe = false;

        boundShaderProgram = 0;
        boundShader = null;
        boundFBO = 0;
        boundFB = null;
        boundRB = 0;

        //boundElementArrayVBO = 0;
        boundVertexArray = 0;
        //boundArrayVBO = 0;
        boundPixelPackPBO = 0;
        numTexturesSet = 0;
        boundTextureUnit = 0;
        stencilTest = false;

        frontStencilStencilFailOperation = StencilOp.Keep;
        frontStencilDepthFailOperation = StencilOp.Keep;
        frontStencilDepthPassOperation = StencilOp.Keep;
        backStencilStencilFailOperation = StencilOp.Keep;
        backStencilDepthFailOperation = StencilOp.Keep;
        backStencilDepthPassOperation = StencilOp.Keep;
        frontStencilFunction = CompareOp.Always;
        backStencilFunction = CompareOp.Always;

        depthFunc = CompareOp.Less;
        alphaFunc = CompareOp.Greater;

        clearColor.set(0, 0, 0, 0);
    }

    /**
     * Resets the RenderContext to default GL state.
     */
    public void reset() {
        init();

        for (int i = 0; i < boundTextures.length; i++) {
            boundTextures[i] = null;
        }

        textureIndexList.reset();

        for (int i = 0; i < boundAttribs.length; i++) {
            boundAttribs[i] = null;
        }

        attribIndexList.reset();
    }
}
