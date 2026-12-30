/*
 * Copyright (c) 2026 jMonkeyEngine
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
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A
 * PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER
 * OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.renderer;

import com.jme3.texture.FrameBuffer;
import com.jme3.texture.FrameBuffer.RenderBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Image.Format;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import java.util.EnumSet;

/**
 * Checks framebuffer blits before changing renderer state or attachment selection.
 */
final class BlitValidation {
    private static final EnumSet<Format> INTEGER_FORMATS = EnumSet.range(Format.R8I, Format.RGBA32UI);

    private BlitValidation() {
    }

    static void check(Renderer renderer, FrameBuffer source, FrameBuffer destination,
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
        RenderBuffer color = colorTarget(renderer, source, sourceAttachment);
        RenderBuffer output = colorTarget(renderer, destination, destinationAttachment);
        checkFeedback(color, destination);
        if (withDepth) {
            if (source.getDepthTarget() == null
                    || (destination != null && destination.getDepthTarget() == null)) {
                throw new IllegalArgumentException("Missing depth attachment");
            }
            checkFeedback(source.getDepthTarget(), destination);
        }

        if (shader) {
            checkTexture(renderer, source, color, false);
            if (withDepth) {
                if (!caps.contains(Caps.DepthTexture)
                        || (caps.contains(Caps.OpenGLES20) && !caps.contains(Caps.OpenGLES30))) {
                    throw new UnsupportedOperationException("Depth blit requires fragment depth output");
                }
                checkTexture(renderer, source, source.getDepthTarget(), true);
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

    private static RenderBuffer colorTarget(Renderer renderer, FrameBuffer buffer, int index) {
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

    private static void checkTexture(Renderer renderer, FrameBuffer source, RenderBuffer target,
            boolean depth) {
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

    private static void checkFeedback(RenderBuffer input, FrameBuffer destination) {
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
}
