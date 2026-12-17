/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.environment.baker;

import com.jme3.backend.Engine;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.renderer.camera.PerspectiveCamera;
import com.jme3.texture.ImageTexture;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.AddressMode;
import com.jme3.vulkan.images.FilterMode;
import com.jme3.vulkan.images.MipmapMode;
import com.jme3.vulkan.images.newimage.BasicTexture;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.images.newimage.SamplerInfo;
import com.jme3.vulkan.material.experimental.ShadingTechnique;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.util.Flag;

import java.util.Collection;

/**
 * Renders the environment into a cube map.
 * <p>
 * Each face is rendered by a camera with a 90° field of view into a texture of its own, then
 * copied into the cube map mirrored, since cube faces are seen from inside the cube while a
 * camera sees the world from outside its image.
 * <p>
 * Every texture a baker creates is in linear color space, and is left in the
 * {@link EngineImage.Layout#ShaderReadOnlyOptimal shader read only} layout once baked.
 *
 * @author Riccardo Balbo
 */
public abstract class GenericEnvBaker implements EnvBaker {

    /**
     * Largest number of mip levels of a specular map.
     */
    protected static final int MAX_SPECULAR_MIPS = 6;

    // direction and up of the camera of each face: +X, -X, +Y, -Y, +Z, -Z
    private static final Vector3f[] FACE_DIRECTIONS = {
            Vector3f.UNIT_X, Vector3f.UNIT_X.negate(), Vector3f.UNIT_Y,
            Vector3f.UNIT_Y.negate(), Vector3f.UNIT_Z, Vector3f.UNIT_Z.negate()
    };
    private static final Vector3f[] FACE_UPS = {
            Vector3f.UNIT_Y, Vector3f.UNIT_Y, Vector3f.UNIT_Z.negate(),
            Vector3f.UNIT_Z, Vector3f.UNIT_Y, Vector3f.UNIT_Y
    };

    protected final Engine engine;
    protected final FrameCycle frames;
    protected final Format colorFormat;
    protected final Format depthFormat;

    /**
     * Samples linearly, between mip levels too, clamping to the edges.
     */
    protected final Sampler linearSampler;
    private final Sampler nearestSampler;
    private final CubeTarget envMap;
    private final ColorRGBA backgroundColor = new ColorRGBA(0f, 0f, 0f, 1f);

    private ImageTexture captureColor;
    private EngineImage captureDepth;
    private FrameBuffer captureFrameBuffer;
    private final PerspectiveCamera[] cameras = new PerspectiveCamera[6];
    private final ViewPort[] viewPorts = new ViewPort[6];
    private BakePass resolvePass, specularPass;

    /**
     * @param engine engine to render with and create resources with
     * @param frames cycle of frames in flight the baker renders in
     * @param colorFormat format of the cube maps, or null for the
     *                    {@link #getBestColorFormat(Engine) best} the device supports
     * @param depthFormat format of the depth buffer the environment is rendered with, or null for
     *                    the {@link #getBestDepthFormat(Engine) best} the device supports
     * @param envSize width and height of a face of the environment map (e.g. 1024)
     */
    protected GenericEnvBaker(Engine engine, FrameCycle frames, Format colorFormat, Format depthFormat, int envSize) {
        if (envSize < 1) {
            throw new IllegalArgumentException("Environment map size must be at least 1: " + envSize);
        }
        this.engine = engine;
        this.frames = frames;
        this.colorFormat = colorFormat != null ? colorFormat : getBestColorFormat(engine);
        this.depthFormat = depthFormat != null ? depthFormat : getBestDepthFormat(engine);
        linearSampler = engine.createSampler(new SamplerInfo()
                .setMinFilter(FilterMode.Linear).setMagFilter(FilterMode.Linear)
                .setMipmapMode(MipmapMode.Linear)
                .setEdgeMode(AddressMode.ClampToEdge, AddressMode.ClampToEdge, AddressMode.ClampToEdge));
        nearestSampler = engine.createSampler(new SamplerInfo()
                .setMinFilter(FilterMode.Nearest).setMagFilter(FilterMode.Nearest)
                .setMipmapMode(MipmapMode.Nearest)
                .setEdgeMode(AddressMode.ClampToEdge, AddressMode.ClampToEdge, AddressMode.ClampToEdge));
        // the spherical harmonics of the environment may be computed on the host
        envMap = new CubeTarget(engine, this.colorFormat, envSize, 1, Flag.of(EngineImage.Role.TransferSrc),
                linearSampler);
    }

    /**
     * Finds the best format for cube maps the device can render to and filter linearly: a 16 bit
     * float format if possible, since lighting exceeds the range of normalized formats.
     *
     * @param engine engine to query
     * @return the format
     * @throws UnsupportedOperationException if the device supports none
     */
    public static Format getBestColorFormat(Engine engine) {
        return engine.findSupportedFormat(EngineImage.Tiling.Optimal,
                Flag.of(FormatFeature.ColorAttachment, FormatFeature.SampledImage, FormatFeature.SampledImageFilterLinear),
                Format.RGBA16_SFloat, Format.RGBA32_SFloat, Format.RGBA8_UNorm)
                .orElseThrow(() -> new UnsupportedOperationException("No color format can be rendered to and filtered."));
    }

    /**
     * Finds the most precise depth format the device can render to.
     *
     * @param engine engine to query
     * @return the format
     * @throws UnsupportedOperationException if the device supports none
     */
    public static Format getBestDepthFormat(Engine engine) {
        return engine.findSupportedFormat(EngineImage.Tiling.Optimal, Flag.of(FormatFeature.DepthStencilAttachment),
                Format.Depth32_SFloat, Format.Depth24_UNorm_Stencil8_UInt, Format.Depth16_UNorm)
                .orElseThrow(() -> new UnsupportedOperationException("No depth format can be rendered to."));
    }

    /**
     * Computes the number of mip levels of a specular map: a full chain, but at most
     * {@value #MAX_SPECULAR_MIPS}, since the roughest levels need little resolution.
     *
     * @param size width and height of a face of mip level 0
     * @return the number of mip levels
     */
    protected static int getSpecularMipLevels(int size) {
        int levels = 32 - Integer.numberOfLeadingZeros(size);
        return Math.min(levels, MAX_SPECULAR_MIPS);
    }

    /**
     * Gets the roughness mip level {@code mip} of {@code mipLevels} is prefiltered for. Shaders
     * sample the specular map at the normalized mip level {@code sqrt(roughness)}, so the inverse
     * maps a level to {@code (mip / (mipLevels - 1))²}.
     *
     * @param mip mip level
     * @param mipLevels number of mip levels
     * @return the roughness, from 0 to 1
     */
    public static float getRoughness(int mip, int mipLevels) {
        if (mipLevels <= 1) {
            return 0f;
        }
        float normalized = (float) mip / (float) (mipLevels - 1);
        return normalized * normalized;
    }

    /**
     * Sets the color the environment is cleared to before it is rendered.
     *
     * @param color background color (not null, unaffected)
     */
    public void setBackgroundColor(ColorRGBA color) {
        backgroundColor.set(color);
        for (ViewPort vp : viewPorts) {
            if (vp != null) {
                vp.setBackgroundColor(color);
            }
        }
    }

    public ColorRGBA getBackgroundColor() {
        return backgroundColor;
    }

    @Override
    public ImageTexture getEnvMap() {
        return envMap.getTexture();
    }

    /**
     * @return format of the cube maps
     */
    public Format getColorFormat() {
        return colorFormat;
    }

    /**
     * @return format of the depth buffer the environment is rendered with
     */
    public Format getDepthFormat() {
        return depthFormat;
    }

    /**
     * Creates a 2D texture to render color to and then sample.
     *
     * @param format color format of the image
     * @param width width in pixels
     * @param height height in pixels
     * @param sampler sampler to read the image with, not owned
     * @return new texture, which owns its image
     */
    protected ImageTexture createColorTarget(Format format, int width, int height, Sampler sampler) {
        EngineImage image = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setFormat(format)
                .setSize(width, height, 1)
                .setRoles(Flag.of(EngineImage.Role.ColorAttachment, EngineImage.Role.Sampled)));
        return new ImageTexture(engine.createImageView(image), sampler);
    }

    @Override
    public void bakeEnvironment(CommandBuffer cmd, Scene scene, Collection<Class<? extends ShadingTechnique>> techniques,
                                Vector3f position, float frustumNear, float frustumFar) {
        int size = envMap.getSize(0);
        if (captureFrameBuffer == null) {
            captureColor = createColorTarget(colorFormat, size, size, nearestSampler);
            captureDepth = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                    .setFormat(depthFormat)
                    .setSize(size, size, 1)
                    .setRoles(Flag.of(EngineImage.Role.DepthStencilAttachment)));
            captureFrameBuffer = new FrameBuffer();
            captureFrameBuffer.addColorTarget(RenderTarget.createColorTarget(captureColor.getView()));
            captureFrameBuffer.setDepthStencilTarget(RenderTarget.createDepthTarget(
                    engine.createImageView(captureDepth, ImageView.Type.TwoDimensional, EngineImage.Aspect.Depth)));
            resolvePass = new BakePass(engine, frames, IBLKernels.RESOLVE);
            resolvePass.setSource(new BasicTexture(captureColor.getView(), nearestSampler));
        }
        for (int face = 0; face < 6; face++) {
            ViewPort vp = getViewPort(face, size, scene);
            PerspectiveCamera cam = cameras[face];
            cam.setPerspective(90f, 1f, frustumNear, frustumFar);
            cam.setLocation(position);
            Vector3f dir = FACE_DIRECTIONS[face], up = FACE_UPS[face];
            cam.setAxes(up.cross(dir), up, dir);
            vp.render(cmd, techniques);
            captureColor.getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
            resolvePass.render(cmd, envMap.frameBuffer(0, face));
        }
        envMap.getTexture().getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
    }

    private ViewPort getViewPort(int face, int size, Scene scene) {
        ViewPort vp = viewPorts[face];
        if (vp == null) {
            cameras[face] = new PerspectiveCamera();
            vp = new ViewPort(cameras[face], new ViewPortArea(size, size));
            vp.setOutputFrameBuffer(captureFrameBuffer);
            vp.setBackgroundColor(backgroundColor);
            // the depth buffer is only needed while the face is rendered
            vp.getLoadStorePolicy()
                    .setColorLoad(EngineImage.Load.Clear).setColorStore(EngineImage.Store.Store)
                    .setDepthLoad(EngineImage.Load.Clear).setDepthStore(EngineImage.Store.DontCare);
            viewPorts[face] = vp;
        }
        vp.setScene(scene);
        return vp;
    }

    /**
     * Records drawing {@code pass} over the six faces of {@code mip} of {@code target}, setting
     * the face it draws before each, and leaves the target in the shader read only layout.
     */
    void renderCube(CommandBuffer cmd, BakePass pass, CubeTarget target, int mip) {
        for (int face = 0; face < 6; face++) {
            pass.getConstants().face.set(face);
            pass.render(cmd, target.frameBuffer(mip, face));
        }
    }

    /**
     * Records prefiltering the environment map into every mip level of {@code specular}.
     */
    void bakeSpecular(CommandBuffer cmd, CubeTarget specular) {
        checkEnvironmentBaked();
        if (specularPass == null) {
            specularPass = new BakePass(engine, frames, IBLKernels.SPECULAR);
            specularPass.setEnvMap(getEnvMap());
        }
        int mips = specular.getMipLevels();
        for (int mip = 0; mip < mips; mip++) {
            specularPass.getConstants().roughness.set(getRoughness(mip, mips));
            renderCube(cmd, specularPass, specular, mip);
        }
        specular.getTexture().getImage().transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
    }

    /**
     * @throws IllegalStateException if the environment map was never baked
     */
    protected void checkEnvironmentBaked() {
        if (getEnvMap().getImage().getLayout() == EngineImage.Layout.Undefined) {
            throw new IllegalStateException("The environment must be baked first.");
        }
    }

    @Override
    public void clean() {
        if (resolvePass != null) {
            resolvePass.release();
            resolvePass = null;
        }
        if (specularPass != null) {
            specularPass.release();
            specularPass = null;
        }
        if (captureFrameBuffer != null) {
            captureColor.destroy();
            captureDepth.destroy();
            captureFrameBuffer = null;
        }
        envMap.destroy();
        linearSampler.destroy();
        nearestSampler.destroy();
    }

}
