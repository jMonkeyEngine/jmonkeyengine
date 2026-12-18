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
import com.jme3.texture.ImageTexture;
import com.jme3.texture.Texture;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.util.Flag;

/**
 * A cube map rendered to face by face: a texture viewing the whole cube, and frame buffers each
 * rendering to one face of one mip level, created as they are first needed.
 */
final class CubeTarget {

    private final Engine engine;
    private final Texture texture;
    private final FrameBuffer[][] frameBuffers;

    /**
     * @param engine allocates the image and creates its views
     * @param format format of the image
     * @param size width and height of a face of mip level 0
     * @param mipLevels number of mip levels
     * @param roles roles the image has besides color attachment and sampled
     * @param sampler sampler of the texture, not owned
     */
    CubeTarget(Engine engine, Format format, int size, int mipLevels, Flag<EngineImage.Role> roles,
               Sampler sampler) {
        this.engine = engine;
        EngineImage image = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setFormat(format)
                .setSize(size, size, 1)
                .setArrayLayers(6)
                .setCubeCompatible()
                .setMipLevels(mipLevels)
                .setRoles(Flag.of(EngineImage.Role.ColorAttachment, EngineImage.Role.Sampled))
                .addRoles(roles));
        texture = new ImageTexture(engine.createImageView(image, ImageView.Type.Cube), sampler);
        frameBuffers = new FrameBuffer[mipLevels][6];
    }

    /**
     * Gets the frame buffer rendering to {@code face} of {@code mip}.
     *
     * @param mip mip level
     * @param face cube face, +X, -X, +Y, -Y, +Z, -Z
     * @return the frame buffer
     */
    FrameBuffer frameBuffer(int mip, int face) {
        FrameBuffer fb = frameBuffers[mip][face];
        if (fb == null) {
            EngineImage image = texture.getImage();
            ImageView view = engine.createImageView(image, ImageView.Type.TwoDimensional, image.getFormat(), ColorSwizzle.NORMAL,
                    image.getFormat().getAspects().getImageAspect(), mip, 1, face, 1);
            fb = new FrameBuffer();
            fb.addColorTarget(RenderTarget.createColorTarget(view));
            frameBuffers[mip][face] = fb;
        }
        return fb;
    }

    /**
     * @param mip mip level
     * @return width and height of a face of {@code mip}
     */
    int getSize(int mip) {
        return Math.max(1, texture.getImage().getSize().x >> mip);
    }

    int getMipLevels() {
        return frameBuffers.length;
    }

    Texture getTexture() {
        return texture;
    }

    /**
     * Destroys the image, with the views of every face.
     */
    void destroy() {
        texture.destroy();
    }

}
